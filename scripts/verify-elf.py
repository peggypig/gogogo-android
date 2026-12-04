#!/usr/bin/env python3
"""Check that a Go Android arm64 executable is a 16 KB compatible PIE."""
import os
import struct
import sys


def fail(message: str) -> None:
    print(f"verify-elf: {message}", file=sys.stderr)
    raise SystemExit(1)


def main() -> None:
    if len(sys.argv) != 2:
        fail("usage: verify-elf.py <path>")

    path = sys.argv[1]
    if not os.path.isfile(path):
        fail(f"{path} is not a file")

    with open(path, "rb") as fh:
        data = fh.read()

    if data[:4] != b"\x7fELF":
        fail("not an ELF file")
    if data[4] != 2:
        fail("not a 64-bit ELF")
    if data[5] != 1:
        fail("not little-endian")

    e_type = struct.unpack_from("<H", data, 16)[0]
    e_machine = struct.unpack_from("<H", data, 18)[0]
    e_phoff = struct.unpack_from("<Q", data, 32)[0]
    e_phentsize, e_phnum = struct.unpack_from("<HH", data, 54)

    if e_type != 3:
        fail(f"e_type is {e_type}, want ET_DYN (3) for a PIE executable")
    if e_machine != 183:
        fail(f"e_machine is {e_machine}, want AArch64 (183)")

    interpreter = None
    load_alignments = []

    for index in range(e_phnum):
        offset = e_phoff + index * e_phentsize
        p_type = struct.unpack_from("<I", data, offset)[0]
        if p_type == 1:
            p_align = struct.unpack_from("<Q", data, offset + 48)[0]
            load_alignments.append(p_align)
        elif p_type == 3:
            p_offset = struct.unpack_from("<Q", data, offset + 8)[0]
            p_filesz = struct.unpack_from("<Q", data, offset + 32)[0]
            interpreter = data[p_offset : p_offset + p_filesz].rstrip(b"\0").decode()

    if interpreter != "/system/bin/linker64":
        fail(f"interpreter is {interpreter!r}, want /system/bin/linker64")
    if not load_alignments:
        fail("no PT_LOAD segments found")
    if any(alignment < 0x4000 for alignment in load_alignments):
        fail(f"LOAD alignment {[hex(a) for a in load_alignments]} is below 16 KB")

    print(f"ELF OK: AArch64 PIE, interpreter={interpreter}, LOAD align={[hex(a) for a in load_alignments]}")


if __name__ == "__main__":
    main()
