#!/usr/bin/env python3
"""Safely inventory assets/Data/FIFA/files.big inside a user-supplied FC Mobile APK.

This tool extracts the BIG container from the APK into a temporary directory,
then records its header and directory index. It does not export proprietary
asset payloads into the project.
"""
from __future__ import annotations
import csv
import struct
import sys
import tempfile
import zipfile
from pathlib import Path

APK_ENTRY = "assets/Data/FIFA/files.big"
SUPPORTED = {b"BIGF", b"BIG4", b"BIGH", b"BIGE"}

def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: inspect_fifa_big.py <client.apk>", file=sys.stderr)
        return 2
    apk = Path(sys.argv[1])
    if not apk.is_file():
        print(f"APK not found: {apk}", file=sys.stderr)
        return 2

    with zipfile.ZipFile(apk) as zf:
        matches = [n for n in zf.namelist() if n.lower() == APK_ENTRY.lower()]
        if not matches:
            print(f"Missing APK entry: {APK_ENTRY}", file=sys.stderr)
            return 3
        info = zf.getinfo(matches[0])
        with tempfile.TemporaryDirectory() as td:
            big_path = Path(td) / "files.big"
            with zf.open(info) as src, big_path.open("wb") as dst:
                while block := src.read(1024 * 1024):
                    dst.write(block)

            raw = big_path.read_bytes()
            out = Path("big-inspection")
            out.mkdir(exist_ok=True)
            (out / "header.txt").write_text(
                f"APK entry: {matches[0]}\n"
                f"Container bytes: {len(raw)}\n"
                f"ZIP compressed bytes: {info.compress_size}\n"
                f"Header hex (first 64 bytes): {raw[:64].hex(' ')}\n"
                f"Signature: {raw[:4]!r}\n",
                encoding="utf-8",
            )

            if len(raw) < 16 or raw[:4] not in SUPPORTED:
                (out / "header.txt").write_text(
                    (out / "header.txt").read_text(encoding="utf-8") +
                    "Directory parser: not run; signature is not a recognized standard BIG header.\n",
                    encoding="utf-8",
                )
                print("Extracted files.big container; format needs further identification.")
                return 0

            archive_size = struct.unpack_from("<I", raw, 4)[0]
            count = struct.unpack_from(">I", raw, 8)[0]
            data_start = struct.unpack_from(">I", raw, 12)[0]
            if archive_size not in (0, len(raw)) or count > 2_000_000 or not (16 <= data_start <= len(raw)):
                print("Header bounds are unusual; refusing to parse directory.", file=sys.stderr)
                return 4

            pos = 16
            rows = []
            for index in range(count):
                if pos + 8 > data_start:
                    raise ValueError(f"Directory truncated at entry {index}")
                offset, size = struct.unpack_from(">II", raw, pos)
                pos += 8
                end = raw.find(b"\0", pos, min(data_start, pos + 4096))
                if end < 0:
                    raise ValueError(f"Missing filename terminator at entry {index}")
                name = raw[pos:end].decode("utf-8", errors="replace")
                pos = end + 1
                if offset > len(raw) or size > len(raw) - offset:
                    raise ValueError(f"Entry {index} points outside archive")
                rows.append((index, name, offset, size))

            with (out / "directory.csv").open("w", newline="", encoding="utf-8") as f:
                writer = csv.writer(f)
                writer.writerow(["index", "name", "offset", "stored_size"])
                writer.writerows(rows)

            (out / "header.txt").write_text(
                f"APK entry: {matches[0]}\nContainer bytes: {len(raw)}\n"
                f"Signature: {raw[:4].decode('ascii')}\n"
                f"Header archive size: {archive_size}\n"
                f"Directory entries: {count}\n"
                f"Data start: {data_start}\n"
                "Directory parser: standard BIG directory parsed successfully.\n"
                "Payload export: intentionally disabled; this report is for asset inventory only.\n",
                encoding="utf-8",
            )
            print(f"Indexed {len(rows)} entries. Reports are in big-inspection/.")
    return 0

if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, zipfile.BadZipFile, ValueError, struct.error) as exc:
        print(f"Inspection failed: {exc}", file=sys.stderr)
        raise SystemExit(5)
