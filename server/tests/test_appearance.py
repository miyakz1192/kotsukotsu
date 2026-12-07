"""九九の見た目（テーマと相棒）と褒め言葉（docs/06 1.8・1.9、docs/05 GET /players/me/appearance・/drawing、REQ-WEB-10）。"""
from __future__ import annotations

import hashlib

import pytest

from app.db.models import User
from app.errors import ApiError
from app.services import appearance as ap
from tests.test_web_flow import follow

PNG = b"\x89PNG\r\n\x1a\n" + b"\x00" * 64
JPEG = b"\xff\xd8\xff\xe0" + b"\x01" * 64


def test_api_defaults_and_needs_device_token(env):
    c = env.c
    r = c.get("/api/v1/players/me/appearance", headers=env.game_headers())
    assert r.status_code == 200, r.text
    j = r.json()
    # 何も設定していなければ今までと同じ見た目
    assert j["theme"] == "standard" and j["buddy"] == "none" and j["buddy_name"] == "" and j["drawing_sha256"] is None
    kinds = {m["kind"] for m in j["praise"]}
    assert kinds == {"any", "streak", "many_correct", "graduated", "day_full"}
    assert all(m["message_id"] and m["text"] for m in j["praise"])
    assert c.get("/api/v1/players/me/drawing", headers=env.game_headers()).status_code == 404
    # 親トークンや不正なトークンでは取れない（端末向け）
    for h in (env.H, env.game_headers("bad")):
        assert c.get("/api/v1/players/me/appearance", headers=h).status_code == 401
        assert c.get("/api/v1/players/me/drawing", headers=h).status_code == 401


def test_each_child_sees_only_own_appearance(env):
    with env.session() as db:
        kid1, kid2 = db.get(User, env.child_id), db.get(User, env.child2_id)
        ap.save_drawing(db, kid2, env.admin_id, PNG)
        ap.save_appearance(db, kid2, env.admin_id, theme="yurufuwa", buddy="drawing", buddy_name="もも")
        ap.save_appearance(db, kid1, env.admin_id, theme="yurufuwa", buddy="cat", buddy_name="")
        db.commit()
    j = env.c.get("/api/v1/players/me/appearance", headers=env.game_headers()).json()  # 端末は kid1（はると）
    assert j["theme"] == "yurufuwa" and j["buddy"] == "cat" and j["buddy_name"] == "ねこさん"
    assert j["drawing_sha256"] is None
    assert env.c.get("/api/v1/players/me/drawing", headers=env.game_headers()).status_code == 404


def test_drawing_validation_and_replace(env):
    with env.session() as db:
        kid = db.get(User, env.child_id)
        admin = db.get(User, env.admin_id)
        for bad in (b"", b"GIF89a" + b"\x00" * 10, b"not an image", b"\x89PNG" + b"\x00" * (ap.MAX_DRAWING + 1)):
            with pytest.raises(ApiError):
                ap.save_drawing(db, kid, env.admin_id, bad)
        with pytest.raises(ApiError):
            ap.save_drawing(db, admin, env.admin_id, PNG)  # 親には付けない
        with pytest.raises(ApiError):  # 絵がないのに drawing は選べない
            ap.save_appearance(db, kid, env.admin_id, theme="standard", buddy="drawing", buddy_name=None)
        a = ap.save_drawing(db, kid, env.admin_id, PNG)
        assert a.drawing_sha256 == hashlib.sha256(PNG).hexdigest() and a.drawing_content_type == "image/png"
        ap.save_appearance(db, kid, env.admin_id, theme="yurufuwa", buddy="drawing", buddy_name="ぴよ")
        db.commit()
    c = env.c
    j = c.get("/api/v1/players/me/appearance", headers=env.game_headers()).json()
    assert j["buddy"] == "drawing" and j["buddy_name"] == "ぴよ" and j["drawing_sha256"] == hashlib.sha256(PNG).hexdigest()
    r = c.get("/api/v1/players/me/drawing", headers=env.game_headers())
    assert r.status_code == 200 and r.content == PNG and r.headers["content-type"] == "image/png"
    # 上書きすると sha256 が変わる（ゲームはこれを見て取り直す）
    with env.session() as db:
        ap.save_drawing(db, db.get(User, env.child_id), env.admin_id, JPEG)
        db.commit()
    j2 = c.get("/api/v1/players/me/appearance", headers=env.game_headers()).json()
    assert j2["drawing_sha256"] == hashlib.sha256(JPEG).hexdigest() != j["drawing_sha256"]
    r = c.get("/api/v1/players/me/drawing", headers=env.game_headers())
    assert r.content == JPEG and r.headers["content-type"] == "image/jpeg"


def test_appearance_validation(env):
    with env.session() as db:
        kid = db.get(User, env.child_id)
        for bad in (dict(theme="dark"), dict(buddy="dragon"), dict(buddy_name="あ" * (ap.MAX_BUDDY_NAME + 1))):
            with pytest.raises(ApiError):
                ap.save_appearance(db, kid, env.admin_id, **{**dict(theme="yurufuwa", buddy="rabbit", buddy_name=""), **bad})
        a = ap.save_appearance(db, kid, env.admin_id, theme="yurufuwa", buddy="rabbit", buddy_name="  ")
        assert a.buddy_name is None and ap.buddy_name(a) == "うさぎさん"


def test_praise_validation_and_render(env):
    with env.session() as db:
        for kind, text in (("other", "すごい"), ("any", ""), ("any", "あ" * 61), ("any", "{balance}"), ("any", "{name"), ("any", "}{")):
            with pytest.raises(ApiError):
                ap.add_praise(db, kind, text)
        m = ap.add_praise(db, "many_correct", "{name}、{correct}もん せいかい！ {buddy}も {points}ポイント {streak}にち")
        assert m.is_active
    v = {"name": "はると", "buddy": "ねこさん", "correct": 24, "points": 30, "streak": 3}
    assert ap.render("{name}、{correct}もん！ {buddy}", v) == "はると、24もん！ ねこさん"


def test_admin_pages_save_and_api_reflects(env):
    c = env.c
    follow(c, "post", "/login", data={"login_id": "admin", "password": "new-password-1"})
    assert "みため" in follow(c, "get", "/users").text
    url = f"/children/{env.child_id}/appearance"
    page = follow(c, "get", url).text
    assert "はると" in page and "ゆるふわ" in page and "下で絵を登録すると選べます" in page
    r = follow(c, "post", url, data={"theme": "yurufuwa", "buddy": "hamster", "buddy_name": "まる"})
    assert "保存しました" in r.text
    assert "絵をアップロード" in follow(c, "post", url, data={"theme": "yurufuwa", "buddy": "drawing"}).text
    j = c.get("/api/v1/players/me/appearance", headers=env.game_headers()).json()
    assert (j["theme"], j["buddy"], j["buddy_name"]) == ("yurufuwa", "hamster", "まる")
    # 絵のアップロード（「この絵を相棒にする」付き）
    r = follow(c, "post", f"/children/{env.child_id}/drawing", files={"file": ("e.png", PNG, "image/png")}, data={"use_now": "1"})
    assert "絵を登録しました" in r.text
    assert "PNG か JPEG" in follow(c, "post", f"/children/{env.child_id}/drawing", files={"file": ("e.gif", b"GIF89a....", "image/gif")}).text
    assert c.get(f"/children/{env.child_id}/drawing").content == PNG
    j = c.get("/api/v1/players/me/appearance", headers=env.game_headers()).json()
    assert j["buddy"] == "drawing" and j["buddy_name"] == "まる" and j["drawing_sha256"]
    # 別の家族の子供や存在しない子供は見られない
    assert "見つかりません" in follow(c, "get", "/children/nope/appearance").text
    # ほめことば：一覧・追加・編集・無効化
    page = follow(c, "get", "/praise").text
    assert "ほめことば" in page and "がんばったね" in page and "はると" in page
    r = follow(c, "post", "/praise/messages", data={"kind": "streak", "text": "{name}、ためしの ほめことば"})
    assert "追加しました" in r.text
    assert "差し込み" in follow(c, "post", "/praise/messages", data={"kind": "any", "text": "{nanika}"}).text
    j = c.get("/api/v1/players/me/appearance", headers=env.game_headers()).json()
    mid = next(m["message_id"] for m in j["praise"] if "ためしの" in m["text"])
    follow(c, "post", f"/praise/messages/{mid}", data={"kind": "any", "text": "{name}、かえた ほめことば"})
    j = c.get("/api/v1/players/me/appearance", headers=env.game_headers()).json()
    assert any(m["message_id"] == mid and m["kind"] == "any" and "かえた" in m["text"] for m in j["praise"])
    follow(c, "post", f"/praise/messages/{mid}", data={"kind": "any", "text": "{name}、かえた ほめことば", "inactive": "1"})
    j = c.get("/api/v1/players/me/appearance", headers=env.game_headers()).json()
    assert not any(m["message_id"] == mid for m in j["praise"])
