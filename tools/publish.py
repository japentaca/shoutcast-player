#!/usr/bin/env python3
"""Publica un AAB en Google Play usando una cuenta de servicio.

Requisitos previos:
  - Cuenta de servicio vinculada y autorizada en Play Console (Configuracion -> Acceso a API).
  - API "Google Play Android Developer API" habilitada en el proyecto de GCP.

Uso:
    python tools/publish.py --aab app/build/outputs/bundle/release/app-release.aab \
        --track production --notes "Primera version publica"

Argumentos opcionales:
    --credentials  ruta al JSON de la cuenta de servicio
    --package      applicationId (por defecto dev.jape.shoutcastplayer)
    --track        production | internal | beta | alpha (por defecto production)
    --notes        notas de la version (opcional)
    --language     idioma de las notas (por defecto es-419)
    --status       completed | draft | inProgress | halted (por defecto completed)
    --dry-run      crea el edit y sube el bundle, pero NO hace commit
"""

import argparse
import os
import sys

from google.oauth2 import service_account
from google.auth.transport.requests import AuthorizedSession

SCOPES = ["https://www.googleapis.com/auth/androidpublisher"]
API = "https://androidpublisher.googleapis.com/androidpublisher/v3"

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def fail(msg):
    print("ERROR:", msg, file=sys.stderr)
    sys.exit(1)


def parse_args():
    p = argparse.ArgumentParser(description="Publica un AAB en Google Play.")
    p.add_argument(
        "--credentials",
        default=os.path.join(REPO_ROOT, "app-autloation-ad98119b68e5.json"),
        help="JSON de la cuenta de servicio",
    )
    p.add_argument("--package", default="dev.jape.shoutcastplayer")
    p.add_argument("--track", default="production")
    p.add_argument(
        "--aab",
        default=os.path.join(REPO_ROOT, "app", "build", "outputs", "bundle", "release", "app-release.aab"),
    )
    p.add_argument("--notes", default=None, help="Notas de la version")
    p.add_argument("--language", default="es-419")
    p.add_argument("--status", default="completed")
    p.add_argument("--phone", default=None, help="Telefono de contacto (E.164, ej. +541136180434)")
    p.add_argument("--email", default=None, help="Email de contacto")
    p.add_argument("--website", default=None, help="Sitio web del desarrollador")
    p.add_argument("--dry-run", action="store_true", help="No hace commit del edit")
    return p.parse_args()


def main():
    args = parse_args()

    if not os.path.exists(args.credentials):
        fail(f"No existe el archivo de credenciales: {args.credentials}")
    if not os.path.exists(args.aab):
        fail(f"No existe el AAB: {args.aab}")

    creds = service_account.Credentials.from_service_account_file(
        args.credentials, scopes=SCOPES
    )
    s = AuthorizedSession(creds)
    print(f"Cuenta: {creds.service_account_email}")

    # 1. Crear edit
    r = s.post(f"{API}/applications/{args.package}/edits")
    r.raise_for_status()
    edit_id = r.json()["id"]
    print(f"Edit creado: {edit_id}")

    try:
        # 2. Subir el AAB
        with open(args.aab, "rb") as f:
            r = s.post(
                f"https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/{args.package}/edits/{edit_id}/bundles?uploadType=media",
                headers={"Content-Type": "application/octet-stream"},
                data=f.read(),
            )
        r.raise_for_status()
        bundle = r.json()
        version_code = str(bundle["versionCode"])
        print(f"Bundle subido: versionCode={version_code}")

        # 3. Actualizar datos de contacto (si se indicaron)
        if args.phone or args.email or args.website:
            details = {}
            if args.email:
                details["contactEmail"] = args.email
            if args.website:
                details["contactWebsite"] = args.website
            if args.phone:
                details["contactPhone"] = args.phone
            r = s.put(
                f"{API}/applications/{args.package}/edits/{edit_id}/details",
                json=details,
            )
            r.raise_for_status()
            print("Datos de contacto actualizados:", details)

        # 4. Crear release en el track
        release = {
            "name": args.notes[:80] if args.notes else version_code,
            "versionCodes": [version_code],
            "status": args.status,
        }
        if args.notes:
            release["releaseNotes"] = [{"language": args.language, "text": args.notes}]

        r = s.put(
            f"{API}/applications/{args.package}/edits/{edit_id}/tracks/{args.track}",
            json={"releases": [release]},
        )
        r.raise_for_status()
        print(f"Release asignado al track '{args.track}' con status '{args.status}'")

        # 5. Commit
        if args.dry_run:
            print("DRY-RUN: no se hizo commit (edit_id=%s)" % edit_id)
            return

        r = s.post(
            f"{API}/applications/{args.package}/edits/{edit_id}:commit",
            json={},
        )
        r.raise_for_status()
        print("Commit OK:", r.json())
    except Exception as e:
        fail(f"Fallo durante la publicacion (edit_id={edit_id}): {e}")


if __name__ == "__main__":
    main()
