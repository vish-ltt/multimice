"""Windows window: shows a pairing QR code and code, and runs the laptop server."""
from __future__ import annotations

import socket
import threading
import tkinter as tk
from tkinter import ttk
from urllib.parse import urlencode

from .link import PORT, lan_addresses, run_server
from .pairing import PairingStore


def pairing_uri(host: str, port: int, secret: str, name: str) -> str:
    return "multimice://pair?" + urlencode({"h": host, "p": port, "s": secret, "n": name})


def _lan_ip() -> str:
    for address in lan_addresses():
        if "." in address and not address.startswith(("127.", "169.254.")):
            return address
    return "not found"


def _qr_image(data: str):
    """Return a Tk image of the QR code, or None if the qrcode package is missing."""
    try:
        import qrcode
        from PIL import ImageTk
    except ImportError:
        return None
    qr = qrcode.QRCode(box_size=7, border=3)
    qr.add_data(data)
    qr.make(fit=True)
    return ImageTk.PhotoImage(qr.make_image(fill_color="black", back_color="white").convert("RGB"))


def launch():
    root = tk.Tk()
    root.title("multimice")
    root.resizable(False, False)

    store = PairingStore()
    code = store.issue_code()
    host = _lan_ip()
    name = socket.gethostname()
    uri = pairing_uri(host, PORT, code, name)

    ttk.Label(root, text="multimice", font=("Segoe UI", 18, "bold")).pack(padx=20, pady=(16, 4))

    image = _qr_image(uri)
    if image is not None:
        label = ttk.Label(root, image=image)
        label.image = image
        label.pack(padx=20, pady=4)
    else:
        ttk.Label(root, text="Install qrcode and pillow to show the QR code.",
                  foreground="#b00020").pack(padx=20, pady=4)

    ttk.Label(root, text="Scan with the multimice app, or enter:", font=("Segoe UI", 11)).pack(pady=(8, 2))
    ttk.Label(root, text=f"IP address:  {host}", font=("Segoe UI", 12, "bold")).pack()
    ttk.Label(root, text=f"Port:  {PORT}", font=("Segoe UI", 12, "bold")).pack()
    ttk.Label(root, text=f"Pairing code:  {code}", font=("Segoe UI", 14, "bold")).pack(pady=(2, 8))

    status = ttk.Label(root, text="●  Waiting for phone", foreground="#666666", font=("Segoe UI", 11))
    status.pack(pady=4)

    def set_status(connected):
        root.after(0, lambda: status.configure(
            text="●  Phone connected" if connected else "●  Waiting for phone",
            foreground="#16833b" if connected else "#666666",
        ))

    def serve():
        try:
            run_server(port=PORT, state_dir=store.directory, on_status=set_status)
        except Exception as exc:
            message = f"●  Server stopped: {exc}"
            root.after(0, lambda: status.configure(text=message, foreground="#b00020"))

    threading.Thread(target=serve, daemon=True).start()
    ttk.Button(root, text="Quit", command=root.destroy).pack(pady=(4, 16))
    root.mainloop()
