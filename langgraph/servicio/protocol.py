"""Gramática cerrada v2. Solo acepta señales procedentes de Java."""

import json
import re

MAX_BYTES = 16 * 1024
MAX_STEPS = 16
MAX_ROUNDS = 4
MAX_CALLS = 3
MAX_MS = 90_000
UUID4 = re.compile(r"[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
REF = re.compile(r"[A-Za-z0-9_-]{1,64}")
CATEGORIES = ("ORDER", "PRODUCT", "OTHER")
ERRORS = ("AUTH", "PROTOCOL", "LIMIT", "GRAPH", "TRANSPORT", "TIMEOUT",
          "SERVICE", "MODEL", "VECTOR", "STORE")
ENVELOPE = {"v", "run", "seq", "type"}
FIELDS = {
    "START": {"remainingMs"},
    "RESULT": {"op", "facts", "remainingMs"},
    "ACK": {"outcome"},
    "ERROR": {"code"},
    "CANCEL": set(),
}
EXECUTION = dict(ref=REF, result=("OK", "EMPTY", "DENIED"), calls=range(1, MAX_CALLS + 1))
FACTS = {
    "CONTEXT": dict(customer=bool, history=bool, intent=("LOCAL", "OUTSIDE", "RECALL", "QUERY")),
    "MEMORY": dict(memory=("USEFUL", "EMPTY", "UNAVAILABLE")),
    "SEARCH": dict(evidence=bool, exact=bool, empty=bool, dataAllowed=bool,
                   toolsAvailable=bool, refs=list),
    "LOCAL_REPLY": dict(kind=("LOCAL", "ABSTAIN")),
    "CALL_MODEL": dict(kind=("TOOLS", "FINAL", "INSUFFICIENT", "TOOL_LIMIT"),
                       round=range(1, MAX_ROUNDS + 1), calls=range(MAX_CALLS + 1), pending=list),
    "VALIDATE_TOOL": dict(ref=REF, allowed=bool, category=CATEGORIES),
    "EXECUTE_ORDER": EXECUTION,
    "EXECUTE_PRODUCT": EXECUTION,
    "VERIFY": dict(supported=bool, citedRefs=list),
    "REVIEW": dict(proposal=bool, escalation=bool),
}


class ProtocolError(ValueError):
    """Entrada inválida. Nunca adjuntar el contenido a la excepción."""


class LimitError(Exception):
    """Presupuesto local agotado."""


def require(condition) -> None:
    if not condition:
        raise ProtocolError()


def unique(pairs: list) -> dict:
    obj = dict(pairs)
    require(len(obj) == len(pairs))
    return obj


def check(obj: dict, schema: dict) -> None:
    """No coercionar booleanos, enteros ni cadenas."""
    require(type(obj) is dict and obj.keys() == schema.keys())
    for name, domain in schema.items():
        value = obj[name]
        match domain:
            case tuple():
                require(type(value) is str and value in domain)
            case range():
                require(type(value) is int and value in domain)
            case re.Pattern():
                require(type(value) is str and domain.fullmatch(value))
            case _:
                require(type(value) is domain)


def validate_facts(op: str, facts: dict) -> None:
    require(type(op) is str and op in FACTS)
    check(facts, FACTS[op])
    for name in ("refs", "citedRefs"):
        if name in facts:
            refs = facts[name]
            require(len(refs) <= 32)
            require(all(type(x) is str and REF.fullmatch(x) for x in refs))
            require(len(refs) == len(set(refs)))
    if op == "CONTEXT":
        require(facts["intent"] != "RECALL" or facts["history"])
    elif op == "SEARCH":
        require(not facts["dataAllowed"] or facts["toolsAvailable"])
        require(facts["empty"] == (not facts["refs"]))
        require(not facts["empty"] or not (facts["evidence"] or facts["exact"]))
    elif op == "CALL_MODEL":
        pending = facts["pending"]
        require(bool(pending) == (facts["kind"] == "TOOLS"))
        require(len(pending) <= MAX_CALLS - facts["calls"])
        for item in pending:
            check(item, dict(ref=REF, category=CATEGORIES))
        require(len({x["ref"] for x in pending}) == len(pending))
    elif op == "VALIDATE_TOOL":
        require(not facts["allowed"] or facts["category"] != "OTHER")


def decode(raw: str) -> dict:
    """Valida el mensaje completo antes de consumir cualquier señal."""
    try:
        require(type(raw) is str and len(raw.encode("utf-8")) <= MAX_BYTES)
        obj = json.loads(raw, object_pairs_hook=unique)
    except (ValueError, RecursionError):
        raise ProtocolError() from None
    require(type(obj) is dict and type(obj.get("type")) is str)
    kind = obj["type"]
    require(kind in FIELDS and obj.keys() == ENVELOPE | FIELDS[kind])
    require(type(obj["v"]) is int and obj["v"] == 2)
    require(type(obj["run"]) is str and UUID4.fullmatch(obj["run"]))
    require(type(obj["seq"]) is int and 0 <= obj["seq"] <= MAX_STEPS)
    if "remainingMs" in obj:
        require(type(obj["remainingMs"]) is int and 0 < obj["remainingMs"] <= MAX_MS)
    match kind:
        case "START":
            require(obj["seq"] == 0)
        case "RESULT":
            require(obj["seq"] > 0)
            validate_facts(obj["op"], obj["facts"])
        case "ACK":
            require(obj["seq"] > 0 and obj["outcome"] in ("LOCAL", "ANSWER", "ABSTAIN"))
        case "ERROR":
            require(obj["code"] in ERRORS)
    return obj
