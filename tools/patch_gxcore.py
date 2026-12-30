#!/usr/bin/env python3
"""Reproduce the KS MCL modification to LeviLauncher's libgxcore.so.

The upstream binary is LeviLauncher-Android commit b2be0e4:
android/app/src/main/jniLibs/arm64-v8a/libgxcore.so

Upstream libgxcore.so validates that its host is LeviLauncher before its
JNI_OnLoad succeeds.  For Minecraft 1.26.70+ the JNI_OnLoad routine at vaddr
0x1a7654 performs TLS/emutls initialization and then rejects any application
ID other than the upstream LeviLauncher package.  KS MCL only patches the
launcher-identity branches; the rest of the validation/initialization routine
(including the application UID check) is preserved.  The appended runtime ZIP
containing libmaesdk.so and libMediaDecoders_Android.so is left untouched.

All three branches are replaced with AArch64 NOP (0x1f2003d5):
  0x1a76d4  tbz w0, #0, 0x1aa338   (cmdline package-name gate)
  0x1aa3cc  b.ne 0x1aa338          (package-name length gate)
  0x1aa574  b.ne 0x1aa338          (package-name hash gate)
"""

from __future__ import annotations

import argparse
import hashlib
import pathlib
import sys

UPSTREAM_SHA256 = "26c73a5fdd71ae18becb316cf4f89aaf38e9db97508f89fec5bcef9e22303749"
PATCHED_SHA256 = "a04bc8143ab09845cfbb875d9c6fb3141b333400d061dd05f51897db93442870"

# Virtual addresses in .text, in ascending order.
PATCH_SITES = {
    0x1A76D4: bytes.fromhex("20630136"),  # 0x36016320 little-endian: tbz w0, #0, ...
    0x1AA3CC: bytes.fromhex("c10e0054"),  # 0x54000ec1 little-endian: b.ne ...
    0x1AA574: bytes.fromhex("01010054"),  # 0x54000101 little-endian: b.ne ...
}
NOP = bytes.fromhex("d503201f")
VADDR_TO_FILE_DELTA = 0x4000
APPENDED_ZIP_OFFSET = 0x337220
UPSTREAM_SIZE = 11003116


def patch(data: bytes) -> bytes:
    if len(data) != UPSTREAM_SIZE:
        raise ValueError(f"unexpected input size: {len(data)} (expected {UPSTREAM_SIZE})")
    digest = hashlib.sha256(data).hexdigest()
    if digest == PATCHED_SHA256:
        return data
    if digest != UPSTREAM_SHA256:
        raise ValueError(f"input is not the expected upstream libgxcore.so (sha256={digest})")

    result = bytearray(data)
    for vaddr, expected in PATCH_SITES.items():
        offset = vaddr - VADDR_TO_FILE_DELTA
        actual = bytes(result[offset : offset + 4])
        if actual != expected:
            raise ValueError(
                f"unexpected instruction at vaddr 0x{vaddr:x}: {actual.hex()} != {expected.hex()}"
            )
        result[offset : offset + 4] = NOP

    if bytes(result[APPENDED_ZIP_OFFSET:]) != data[APPENDED_ZIP_OFFSET:]:
        raise ValueError("appended runtime archive changed during patching")
    output = bytes(result)
    if hashlib.sha256(output).hexdigest() != PATCHED_SHA256:
        raise ValueError("patched output does not match the validated binary")
    return output


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=pathlib.Path, help="pristine upstream libgxcore.so")
    parser.add_argument(
        "-o",
        "--output",
        type=pathlib.Path,
        help="output path (defaults to patching the input file in place)",
    )
    args = parser.parse_args()
    data = args.input.read_bytes()
    result = patch(data)
    target = args.output or args.input
    target.write_bytes(result)
    print(f"wrote {target} sha256={hashlib.sha256(result).hexdigest()}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
