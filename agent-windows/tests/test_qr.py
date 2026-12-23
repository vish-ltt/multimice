import pytest

from multimice.qr import parse_pairing_uri


def test_pairing_uri_parser():
    parsed = parse_pairing_uri("multimice://pair?h=192.168.1.3&p=47800&s=ABC123&n=Desk")
    assert parsed == {"host": "192.168.1.3", "port": 47800, "secret": "ABC123", "name": "Desk"}


@pytest.mark.parametrize("value", ["https://pair?h=a&p=1&s=x&n=y", "multimice://pair?h=a&p=70000&s=x&n=y", "multimice://pair?h=a&p=1&s=x&s=y&n=z"])
def test_rejects_invalid_pairing_uri(value):
    with pytest.raises(ValueError):
        parse_pairing_uri(value)
