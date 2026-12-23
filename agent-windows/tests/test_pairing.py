import json

from multimice.pairing import CODE_LIFETIME_SECONDS, PairingStore


def test_pairing_code_is_six_digits_and_persisted(tmp_path):
    now = [1000.0]
    store = PairingStore(tmp_path, clock=lambda: now[0])
    code = store.issue_code()
    assert len(code) == 6 and code.isdigit()
    assert store.verify_code(code)
    record = json.loads((tmp_path / "pairing.json").read_text())
    assert record["expires_at"] == 1000.0 + CODE_LIFETIME_SECONDS


def test_pairing_code_expires_and_wrong_code_fails(tmp_path):
    now = [1000.0]
    store = PairingStore(tmp_path, clock=lambda: now[0])
    code = store.issue_code()
    assert not store.verify_code("000000" if code != "000000" else "000001")
    now[0] += CODE_LIFETIME_SECONDS + 0.01
    assert not store.verify_code(code)
    assert store.current_code() is None


def test_secret_expires_and_is_single_use(tmp_path):
    now = [100.0]
    store = PairingStore(tmp_path, clock=lambda: now[0])
    secret = store.issue_secret()
    assert len(secret) == 26
    assert store.verify_pairing_token(secret)
    store.consume_code()
    assert not store.verify_pairing_token(secret)
    secret = store.issue_secret()
    now[0] += CODE_LIFETIME_SECONDS + 1
    assert not store.verify_pairing_token(secret)
