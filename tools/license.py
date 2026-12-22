#!/usr/bin/env python3
"""Makes unlock codes for the edition of VaultFlow sold outside Google Play.

Needs: pip install cryptography

  python tools/license.py keygen                 once: writes license-private-key.pem and prints the public key
  python tools/license.py sign K7QP-2MXA         per sale: prints the code for that buyer's app ID
  python tools/license.py page                   once: writes vaultflow-code-maker.html, which makes codes on a phone, offline

The public key goes into vaultflow.licensePublicKey in gradle.properties.
Anyone holding the private key, or the page made from it, can make free codes, so keep both off GitHub and keep a backup:
without it you cannot make codes for apps you already handed out.
"""
import base64
import re
import sys
from pathlib import Path

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

KEY = Path("license-private-key.pem")


def public_text(key) -> str:
    der = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    return base64.b64encode(der).decode()


def keygen() -> None:
    if KEY.exists():
        sys.exit(f"{KEY} already exists. Making a new key would break every code sold so far.")
    key = ec.generate_private_key(ec.SECP256R1())
    KEY.write_bytes(key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8, serialization.NoEncryption()))
    KEY.chmod(0o600)
    print(f"vaultflow.licensePublicKey={public_text(key)}")


def load_key():
    if not KEY.exists():
        sys.exit(f"{KEY} is not in this folder.")
    return serialization.load_pem_private_key(KEY.read_bytes(), password=None)


def page() -> None:
    template = Path(__file__).with_name("code-maker.html").read_text(encoding="utf-8")
    secret = f"{load_key().private_numbers().private_value:064x}"
    out = Path("vaultflow-code-maker.html")
    out.write_text(template.replace("__KEY__", secret), encoding="utf-8")
    out.chmod(0o600)
    print(f"Wrote {out}. It contains the private key.")


def sign(app_id: str) -> None:
    app_id = app_id.strip().upper()
    if not re.fullmatch(r"[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}", app_id):
        sys.exit("That is not an app ID. It looks like K7QP-2MXA and never contains 0, O, 1 or I.")
    signature = load_key().sign(f"VF1|{app_id}|pro".encode(), ec.ECDSA(hashes.SHA256()))
    print("VF1." + base64.urlsafe_b64encode(signature).decode().rstrip("="))


if __name__ == "__main__":
    if sys.argv[1:] == ["keygen"]:
        keygen()
    elif sys.argv[1:] == ["page"]:
        page()
    elif len(sys.argv) == 3 and sys.argv[1] == "sign":
        sign(sys.argv[2])
    else:
        sys.exit(__doc__)
