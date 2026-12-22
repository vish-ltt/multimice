import argparse
import logging
import json
import socket
import time
from .pairing import PairingStore, user_state_dir

class JsonFormatter(logging.Formatter):
    def format(self, record):
        return json.dumps({"level": record.levelname.lower(), "event": record.getMessage()})

def main():
    parser = argparse.ArgumentParser(prog="multimice", description="Secure phone trackpad link for the laptop")
    parser.add_argument("--pairing-code", action="store_true", help="create and print a fresh 6-digit code (valid 10 minutes)")
    sub = parser.add_subparsers(dest="command")
    start = sub.add_parser("start", help="start the TLS laptop server and accept a paired phone")
    start.add_argument("--port", type=int, default=47800, help="TCP listen port (default: 47800)")
    start.add_argument("--no-camera", action="store_true", help="do not start webcam capture")
    parser.add_argument("--test-listen", action="store_true", help=argparse.SUPPRESS)
    args = parser.parse_args()
    logging.basicConfig(level=logging.INFO)
    if args.pairing_code:
        print(PairingStore().issue_code())
    elif args.test_listen:
        with socket.create_server(("127.0.0.1", 47800), reuse_port=False):
            print("READY 127.0.0.1:47800", flush=True)
            while True:
                time.sleep(1)
    elif args.command == "start":
        from .link import run_server, lan_addresses
        store = PairingStore()
        code = store.current_code() or store.issue_code()
        print("Laptop IP addresses: " + ", ".join(lan_addresses()), flush=True)
        print(f"Port: {args.port}", flush=True)
        print(f"Pairing code: {code} (valid for up to 10 minutes)", flush=True)
        run_server(port=args.port, state_dir=user_state_dir())
    else:
        parser.print_help()

if __name__ == "__main__":
    main()
