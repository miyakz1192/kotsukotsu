"""苦手な問題とチャレンジに混ぜる数（docs/06 1.3、docs/05 GET /players/me/practice、REQ-GAME-26、REQ-WEB-11）。"""
from __future__ import annotations

from datetime import timedelta

import pytest

from app.db.models import Answer, User
from app.errors import ApiError
from app.services import practice
from tests.conftest import uid
from tests.test_web_flow import follow


def challenge(env, qs, headers=None):
    """qs: [(a, b, 正解か)]。1プレイずつ日を進めて送る（1日の上限に当たらないように）。"""
    env.fake_clock.advance(days=1)
    ended = env.fake_clock.now
    answers = [{"seq": i + 1, "a": a, "b": b, "answer": a * b if ok else a * b + 1, "elapsed_ms": 900}
               for i, (a, b, ok) in enumerate(qs)]
    body = {"play_id": uid(), "mode": "challenge", "dan": None,
            "started_at_device": (ended - timedelta(seconds=60)).isoformat().replace("+00:00", "Z"),
            "ended_at_device": ended.isoformat().replace("+00:00", "Z"),
            "was_offline": False, "client_rule_version": 1, "answers": answers}
    r = env.c.post("/api/v1/play-sessions", json=body, headers=headers or env.game_headers())
    assert r.status_code in (200, 201), r.text


def weak(env):
    with env.session() as db:
        return [(w.a, w.b) for w in practice.weak_questions(db, env.child_id)]


def test_recent_window_and_order(env):
    # 7×8：まちがい2回、6×7：まちがい1回（あとから）、3×4：正解だけ
    challenge(env, [(7, 8, False), (7, 8, False), (3, 4, True)])
    challenge(env, [(6, 7, False), (3, 4, True)])
    assert weak(env) == [(7, 8), (6, 7)]
    # 同じまちがいの数なら、最後にまちがえたのが新しい方が先
    challenge(env, [(9, 9, False)])
    assert weak(env) == [(7, 8), (9, 9), (6, 7)]
    # 5回つづけて正解すると外れる（古いまちがいは数えない）
    challenge(env, [(7, 8, True)] * 4)
    assert (7, 8) in weak(env)
    challenge(env, [(7, 8, True)])
    assert (7, 8) not in weak(env)
    with env.session() as db:
        w = {(x.a, x.b): x for x in practice.weak_questions(db, env.child_id)}
    assert (w[(6, 7)].recent_n, w[(6, 7)].recent_wrong, w[(6, 7)].total_n, w[(6, 7)].total_correct) == (1, 1, 1, 0)


def test_over_cap_ignored_and_limit(env):
    challenge(env, [(1, b, False) for b in range(1, 7)])  # 12問まちがい
    challenge(env, [(2, b, False) for b in range(1, 7)])
    assert len(weak(env)) == practice.LIMIT
    with env.session() as db:
        for ans in db.query(Answer).all():
            ans.over_cap = True  # 上限を超えた回答は数えない
        db.commit()
    assert weak(env) == []


def test_settings_default_and_validation(env):
    with env.session() as db:
        kid, admin = db.get(User, env.child_id), db.get(User, env.admin_id)
        assert practice.weak_mix(db, env.child_id) == practice.DEFAULT_WEAK_MIX == 2
        for bad in (-1, 10):
            with pytest.raises(ApiError):
                practice.save_weak_mix(db, kid, env.admin_id, bad)
        with pytest.raises(ApiError):
            practice.save_weak_mix(db, admin, env.admin_id, 3)
        practice.save_weak_mix(db, kid, env.admin_id, 0)
        assert practice.weak_mix(db, env.child_id) == 0


def test_api_auth_and_per_child(env):
    c = env.c
    j = c.get("/api/v1/players/me/practice", headers=env.game_headers()).json()
    assert j == {"weak_mix": 2, "weak": [], "settings_updated_at": None}
    for h in (env.H, env.game_headers("bad")):
        assert c.get("/api/v1/players/me/practice", headers=h).status_code == 401
    challenge(env, [(4, 6, False)])
    with env.session() as db:
        practice.save_weak_mix(db, db.get(User, env.child2_id), env.admin_id, 7)  # 別の子供の設定は見えない
        db.commit()
    j = c.get("/api/v1/players/me/practice", headers=env.game_headers()).json()
    assert j["weak_mix"] == 2 and j["weak"] == [{"a": 4, "b": 6}]


def test_admin_page_save_and_api_reflects(env):
    c = env.c
    challenge(env, [(8, 7, False), (8, 7, True)])
    follow(c, "post", "/login", data={"login_id": "admin", "password": "new-password-1"})
    url = f"/children/{env.child_id}/plays"
    page = follow(c, "get", url).text
    assert "8 × 7" in page and "1/2" in page and "まぜる数" in page
    r = follow(c, "post", f"/children/{env.child_id}/practice", data={"weak_mix": "4"})
    assert "保存しました" in r.text
    assert "0〜9" in follow(c, "post", f"/children/{env.child_id}/practice", data={"weak_mix": "12"}).text
    assert "0〜9" in follow(c, "post", f"/children/{env.child_id}/practice", data={"weak_mix": "abc"}).text
    j = c.get("/api/v1/players/me/practice", headers=env.game_headers()).json()
    assert j["weak_mix"] == 4 and j["weak"] == [{"a": 8, "b": 7}] and j["settings_updated_at"]
