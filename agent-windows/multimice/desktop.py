"""Small Windows-friendly QR window for first pairing."""
from __future__ import annotations

import base64
import socket
import threading
import tkinter as tk
from tkinter import ttk
from urllib.parse import urlencode

import qrcode
from PIL import ImageTk

from .discovery import Advertisement, primary_ipv4
from .link import PORT, ensure_server_certificate, run_server
from .pairing import PairingStore


def pairing_uri(host: str, port: int, secret: str, name: str) -> str:
    return "multimice://pair?" + urlencode({"h": host, "p": port, "s": secret, "n": name})


def launch():
    root = tk.Tk()
    root.title("multimice")
    root.resizable(False, False)
    state = PairingStore()
    secret = state.issue_secret()
    host = primary_ipv4()
    name = socket.gethostname()
    cert, _ = ensure_server_certificate(state.directory)
    uri = pairing_uri(host, PORT, secret, name)
    qr = qrcode.QRCode(box_size=7, border=3)
    qr.add_data(uri)
    qr.make(fit=True)
    image = ImageTk.PhotoImage(qr.make_image(fill_color="black", back_color="white").convert("RGB"))
    ttk.Label(root, image=image).pack(padx=20, pady=(20, 4))
    ttk.Label(root, text="Scan this with the multimice app", font=("Segoe UI", 12)).pack(pady=4)
    status = ttk.Label(root, text="●  Waiting for phone", foreground="#666666", font=("Segoe UI", 11))
    status.pack(pady=4)
    ttk.Button(root, text="Quit", command=root.destroy).pack(pady=(4, 16))

    def set_status(connected):
        root.after(0, lambda: status.configure(
            text="●  Phone connected" if connected else "●  Waiting for phone",
            foreground="#16833b" if connected else "#666666",
        ))

    def serve():
        advertisement = None
        try:
            advertisement = Advertisement(PORT, str(cert), name)
            run_server(port=PORT, state_dir=state.directory, on_status=set_status)
        finally:
            if advertisement:
                advertisement.close()

    threading.Thread(target=serve, daemon=True).start()
    root.protocol("WM_DELETE_WINDOW", root.withdraw)
    root.mainloop()
