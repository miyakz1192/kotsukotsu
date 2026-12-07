"""九九の見た目（テーマと相棒）と、遊び終わったときの褒め言葉（docs/06 1.8・1.9、REQ-GAME-23〜25、REQ-WEB-10）。

サーバは設定・絵・文言を持って配るだけ。絵の縮小と背景の透明化は九九アプリ側で行う（依存ライブラリを増やさないため）。
相棒キャラは九九アプリに入っているオリジナルの絵か、子供本人が描いた絵。既存作品のキャラクターは使わない。
"""
from __future__ import annotations

import hashlib
import re

from sqlalchemy import select
from sqlalchemy.orm import Session

from app import config
from app.clock import now_utc
from app.db.models import ChildAppearance, PraiseMessage, User  # noqa: F401（web から look.ChildAppearance を使う）
from app.errors import ApiError

THEMES = {"standard": "ふつう", "yurufuwa": "ゆるふわ"}
BUDDIES = {"none": "なし", "rabbit": "うさぎ", "cat": "ねこ", "hamster": "ハムスター", "drawing": "じぶんで かいた え"}
BUDDY_DEFAULT_NAME = {"none": "", "rabbit": "うさぎさん", "cat": "ねこさん", "hamster": "ハムスターさん", "drawing": "あいぼう"}
MAX_BUDDY_NAME = 10

KINDS = ("any", "streak", "many_correct", "graduated", "day_full")
KIND_LABEL = {"any": "いつでも", "streak": "れんぞく2日以上", "many_correct": "10問以上せいかい",
              "graduated": "そつぎょうした", "day_full": "きょうの上限まで"}
PLACEHOLDERS = {
    "name": "表示名",
    "buddy": "相棒の呼び名",
    "correct": "きょう せいかいした もんだいの かず",
    "points": "きょう もらった ポイント",
    "streak": "れんぞく日数",
}
MAX_TEXT = 60
MAX_DRAWING = 8 * 1024 * 1024

DEFAULT_PRAISE = [
    ("any", "{name}、きょうも よく がんばったね！"),
    ("any", "さいごまで できて えらい！"),
    ("any", "{buddy}も にっこり。また あそぼうね"),
    ("any", "きょうの {name}、とっても かっこよかったよ"),
    ("any", "{points}ポイント ゲット！ おつかれさま"),
    ("any", "こつこつ できる {name}は すごい！"),
    ("any", "あたま いっぱい つかったね。ゆっくり やすんでね"),
    ("any", "まちがえても あきらめなかったね。えらい！"),
    ("any", "{buddy}が「すごいね」って いってるよ"),
    ("any", "やった ぶんだけ つよく なってるよ"),
    ("streak", "れんぞく {streak}にち！ {buddy}も うれしいって"),
    ("streak", "{streak}にち つづけてるね。ほんとうに すごい！"),
    ("streak", "まいにち えらいね。あしたも まってるよ"),
    ("many_correct", "{correct}もん も せいかい！ すごい！"),
    ("many_correct", "せいかい いっぱい！ {name}は 九九 めいじん"),
    ("graduated", "そつぎょう おめでとう！ {buddy}と おいわいだね"),
    ("graduated", "あたらしい だんも できるように なったね！"),
    ("day_full", "きょうの ぶん ぜんぶ できたね！ さいこう！"),
    ("day_full", "まんタンまで がんばった！ {name}、すごすぎる！"),
    ("day_full", "きょうは もう ばっちり。また あしたね"),
]

_PH = re.compile(r"\{([a-z_]+)\}")
_PNG = b"\x89PNG\r\n\x1a\n"
_JPEG = b"\xff\xd8\xff"


def _bad(msg: str) -> ApiError:
    return ApiError(400, "INVALID_REQUEST", msg)


# ---------- テーマと相棒 ----------

def get_appearance(db: Session, user_id: str) -> ChildAppearance:
    """子供の見た目（行がなければ既定値の行を作る。今までと同じ見た目）。"""
    a = db.get(ChildAppearance, user_id)
    if a is None:
        a = ChildAppearance(user_id=user_id, theme="standard", buddy="none", updated_at=now_utc())
        db.add(a)
        db.flush()
    return a


def buddy_name(a: ChildAppearance) -> str:
    return (a.buddy_name or "").strip() or BUDDY_DEFAULT_NAME.get(a.buddy, "")


def save_appearance(db: Session, child: User, actor_id: str | None, *, theme: str, buddy: str,
                    buddy_name: str | None) -> ChildAppearance:
    if child.role != "child":
        raise _bad("子供を選んでください")
    if theme not in THEMES:
        raise _bad("テーマが不正です")
    if buddy not in BUDDIES:
        raise _bad("相棒が不正です")
    name = (buddy_name or "").strip()
    if len(name) > MAX_BUDDY_NAME:
        raise _bad(f"相棒の呼び名は{MAX_BUDDY_NAME}字以内にしてください")
    a = get_appearance(db, child.user_id)
    if buddy == "drawing" and not a.drawing_sha256:
        raise _bad("「じぶんで かいた え」を選ぶ前に、絵をアップロードしてください")
    a.theme, a.buddy, a.buddy_name, a.updated_at, a.updated_by = theme, buddy, name or None, now_utc(), actor_id
    db.flush()
    return a


def drawing_content_type(data: bytes) -> str | None:
    if data.startswith(_PNG):
        return "image/png"
    if data.startswith(_JPEG):
        return "image/jpeg"
    return None


def drawing_path(user_id: str):
    return config.DRAWING_DIR / user_id


def save_drawing(db: Session, child: User, actor_id: str | None, data: bytes) -> ChildAppearance:
    """本人が描いた絵（紙を撮った写真）。PNG／JPEG、8MBまで。前の絵は上書きする。"""
    if child.role != "child":
        raise _bad("子供を選んでください")
    if not data:
        raise _bad("絵のファイルを選んでください")
    if len(data) > MAX_DRAWING:
        raise _bad("絵のファイルが大きすぎます（8MBまで）")
    ctype = drawing_content_type(data)
    if ctype is None:
        raise _bad("絵は PNG か JPEG の画像にしてください")
    config.DRAWING_DIR.mkdir(parents=True, exist_ok=True)
    path = drawing_path(child.user_id)
    tmp = path.with_suffix(".tmp")
    tmp.write_bytes(data)
    tmp.replace(path)
    a = get_appearance(db, child.user_id)
    a.drawing_sha256, a.drawing_content_type = hashlib.sha256(data).hexdigest(), ctype
    a.updated_at, a.updated_by = now_utc(), actor_id
    db.flush()
    return a


# ---------- 褒め言葉 ----------

def _ensure_praise(db: Session) -> None:
    if db.scalars(select(PraiseMessage).limit(1)).first() is None:
        for i, (kind, text) in enumerate(DEFAULT_PRAISE):
            db.add(PraiseMessage(kind=kind, text=text, is_active=True, sort=i, updated_at=now_utc()))
        db.flush()


def _check(kind: str, text: str) -> str:
    if kind not in KINDS:
        raise _bad("褒め言葉の種類が不正です")
    text = (text or "").strip()
    if not text:
        raise _bad("褒め言葉を入力してください")
    if len(text) > MAX_TEXT:
        raise _bad(f"褒め言葉は{MAX_TEXT}字以内にしてください")
    unknown = [n for n in _PH.findall(text) if n not in PLACEHOLDERS]
    if unknown:
        raise _bad(f"使えない差し込みです：{{{unknown[0]}}}")
    rest = _PH.sub("", text)
    if "{" in rest or "}" in rest:
        raise _bad("差し込みの { } が閉じていません")
    return text


def list_praise(db: Session, active_only: bool = False) -> list[PraiseMessage]:
    _ensure_praise(db)
    q = select(PraiseMessage).order_by(PraiseMessage.sort, PraiseMessage.updated_at)
    if active_only:
        q = q.where(PraiseMessage.is_active.is_(True))
    return list(db.scalars(q))


def add_praise(db: Session, kind: str, text: str) -> PraiseMessage:
    text = _check(kind, text)
    last = max((m.sort for m in list_praise(db)), default=-1)
    m = PraiseMessage(kind=kind, text=text, is_active=True, sort=last + 1, updated_at=now_utc())
    db.add(m)
    db.flush()
    return m


def update_praise(db: Session, message_id: str, kind: str, text: str, is_active: bool) -> PraiseMessage:
    m = db.get(PraiseMessage, message_id)
    if m is None:
        raise ApiError(404, "NOT_FOUND", "褒め言葉が見つかりません")
    m.kind, m.text, m.is_active, m.updated_at = kind, _check(kind, text), is_active, now_utc()
    db.flush()
    return m


def render(text: str, values: dict) -> str:
    return _PH.sub(lambda mo: str(values.get(mo.group(1), mo.group(0))), text)


# ---------- ゲームへ配る ----------

def payload(db: Session, user_id: str) -> dict:
    a = get_appearance(db, user_id)
    has_drawing = bool(a.drawing_sha256) and drawing_path(user_id).exists()
    buddy = a.buddy if (a.buddy != "drawing" or has_drawing) else "none"
    return {
        "theme": a.theme,
        "buddy": buddy,
        "buddy_name": buddy_name(a) if buddy != "none" else "",
        "drawing_sha256": a.drawing_sha256 if has_drawing else None,
        "praise": [{"message_id": m.message_id, "kind": m.kind, "text": m.text} for m in list_praise(db, active_only=True)],
        "updated_at": a.updated_at,
    }
