"""苦手な問題と、チャレンジに混ぜる数（docs/06 1.3・2.x、REQ-GAME-26、REQ-WEB-11）。

苦手の基準（docs/08 2026-12-09）：問題（a×b）ごとに直近 WINDOW 回の回答（上限超過は除く）を見て、
まちがいが1回以上あれば苦手。直近のまちがいが多い順、同じなら最後にまちがえたのが新しい順に LIMIT 問。
5回続けて正解すると一覧から外れる。ポイントの計算には関係しない。
"""
from __future__ import annotations

from dataclasses import dataclass

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.clock import now_utc
from app.db.models import Answer, ChildPracticeSettings, User
from app.errors import ApiError

WINDOW = 5
LIMIT = 10
DEFAULT_WEAK_MIX = 2
MAX_WEAK_MIX = 9


@dataclass(frozen=True)
class WeakQuestion:
    a: int
    b: int
    recent_n: int       # 直近の回答数（最大 WINDOW）
    recent_wrong: int   # そのうちのまちがい
    total_n: int        # 全期間の回答数
    total_correct: int  # 全期間の正解数


def weak_questions(db: Session, user_id: str, game_title_id: str = "kuku-challenge",
                   window: int = WINDOW, limit: int = LIMIT) -> list[WeakQuestion]:
    rows = db.execute(
        select(Answer.answer_id, Answer.a, Answer.b, Answer.is_correct)
        .where(Answer.user_id == user_id, Answer.game_title_id == game_title_id, Answer.over_cap.is_(False))
        .order_by(Answer.answer_id.desc())
    )
    recent: dict[tuple[int, int], list[tuple[int, bool]]] = {}
    total: dict[tuple[int, int], list[int]] = {}
    for answer_id, a, b, ok in rows:
        k = (a, b)
        t = total.setdefault(k, [0, 0])
        t[0] += 1
        t[1] += bool(ok)
        r = recent.setdefault(k, [])
        if len(r) < window:
            r.append((answer_id, bool(ok)))
    out = []
    for k, r in recent.items():
        wrong = [aid for aid, ok in r if not ok]
        if wrong:
            out.append((len(wrong), max(wrong), WeakQuestion(k[0], k[1], len(r), len(wrong), *total[k])))
    out.sort(key=lambda x: (-x[0], -x[1]))
    return [w for _, _, w in out[:limit]]


def weak_mix(db: Session, user_id: str) -> int:
    s = db.get(ChildPracticeSettings, user_id)
    return DEFAULT_WEAK_MIX if s is None else s.weak_mix


def save_weak_mix(db: Session, child: User, actor_id: str | None, value: int) -> ChildPracticeSettings:
    if child.role != "child":
        raise ApiError(400, "INVALID_REQUEST", "子供を選んでください")
    if not isinstance(value, int) or not 0 <= value <= MAX_WEAK_MIX:
        raise ApiError(400, "INVALID_REQUEST", f"まぜる数は 0〜{MAX_WEAK_MIX} にしてください")
    s = db.get(ChildPracticeSettings, child.user_id)
    if s is None:
        s = ChildPracticeSettings(user_id=child.user_id)
        db.add(s)
    s.weak_mix, s.updated_at, s.updated_by = value, now_utc(), actor_id
    db.flush()
    return s


def payload(db: Session, user_id: str, game_title_id: str) -> dict:
    s = db.get(ChildPracticeSettings, user_id)
    return {
        "weak_mix": DEFAULT_WEAK_MIX if s is None else s.weak_mix,
        "weak": [{"a": w.a, "b": w.b} for w in weak_questions(db, user_id, game_title_id)],
        "settings_updated_at": None if s is None else s.updated_at,
    }
