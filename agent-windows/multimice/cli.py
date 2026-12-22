import argparse
import logging
import json
import socket
from .link import pairing_code

class JsonFormatter(logging.Formatter):
    def format(self, record):
        return json.dumps({"level": record.levelname.lower(), "event": record.getMessage()})

def main():
    parser = argparse.ArgumentParser(prog="multimice")
    parser.add_argument("--pairing-code", action="store_true")
    parser.add_argument("--test-listen", action="store_true", help=argparse.SUPPRESS)
    args = parser.parse_args()
    logging.basicConfig(level=logging.INFO)
    if args.pairing_code:
        print(pairing_code())
    elif args.test_listen:
        with socket.create_server(("127.0.0.1", 47800), reuse_port=False):
            print("READY 127.0.0.1:47800", flush=True)
            import time
            while True:
                time.sleep(1)

if __name__ == "__main__":
    main()
