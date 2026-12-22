import argparse
import logging
import json
import secrets
from .link import pairing_code

class JsonFormatter(logging.Formatter):
    def format(self, record):
        return json.dumps({"level": record.levelname.lower(), "event": record.getMessage()})

def main():
    parser = argparse.ArgumentParser(prog="multimice")
    parser.add_argument("--pairing-code", action="store_true")
    args = parser.parse_args()
    logging.basicConfig(level=logging.INFO)
    if args.pairing_code:
        print(pairing_code())

if __name__ == "__main__":
    main()
