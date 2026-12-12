#!/usr/bin/env python3
"""DroidPy Android-native toolchain and shared-library diagnostics.

This helper never loads an arbitrary shared object. ELF metadata is inspected
statically so ABI and DT_NEEDED checks are safe for untrusted package files.
"""
from __future__ import annotations

import argparse
import importlib.machinery
import os
import platform
import shutil
import struct
import subprocess
import sys
import sysconfig
from dataclasses import dataclass
from pathlib import Path

EM_AARCH64 = 183
EM_ARM = 40
EM_X86_64 = 62
EM_386 = 3
ET_DYN = 3
PT_LOAD = 1
PT_DYNAMIC = 2
DT_NULL = 0
DT_NEEDED = 1
DT_STRTAB = 5
DT_STRSZ = 10
DT_SONAME = 14
DT_RPATH = 15
DT_RUNPATH = 29

TOOLCHAINS = {
    "python-native": ("clang", "cmake", "ninja", "make", "pkg-config", "binutils"),
    "cpp": ("clang", "cmake", "ninja", "make", "pkg-config", "binutils"),
    "rust": ("rust", "clang", "make", "pkg-config", "binutils"),
    "all": ("clang", "cmake", "ninja", "make", "pkg-config", "binutils", "rust"),
}

@dataclass(frozen=True)
class ElfInfo:
    bits: int
    machine: int
    elf_type: int
    needed: tuple[str, ...]
    soname: str | None
    rpath: str | None
    runpath: str | None


def _cstring(data: bytes, offset: int) -> str:
    if offset < 0 or offset >= len(data):
        return ""
    end = data.find(b"\0", offset)
    if end < 0:
        end = len(data)
    return data[offset:end].decode("utf-8", "replace")


def read_elf(path: str | os.PathLike[str]) -> ElfInfo:
    """Read ELF headers and dynamic tags without executing or loading the file."""
    raw = Path(path).read_bytes()
    if len(raw) < 16 or raw[:4] != b"\x7fELF":
        raise ValueError("不是 ELF 動態函式庫")
    elf_class, encoding = raw[4], raw[5]
    if elf_class not in (1, 2) or encoding not in (1, 2):
        raise ValueError("不支援的 ELF class 或 byte order")
    endian = "<" if encoding == 1 else ">"
    bits = 32 if elf_class == 1 else 64
    if bits == 64:
        header_fmt = endian + "16sHHIQQQIHHHHHH"
        ph_fmt = endian + "IIQQQQQQ"
        dyn_fmt = endian + "qQ"
    else:
        header_fmt = endian + "16sHHIIIIIHHHHHH"
        ph_fmt = endian + "IIIIIIII"
        dyn_fmt = endian + "iI"
    header_size = struct.calcsize(header_fmt)
    if len(raw) < header_size:
        raise ValueError("ELF 標頭不完整")
    header = struct.unpack_from(header_fmt, raw, 0)
    elf_type, machine = header[1], header[2]
    phoff, phentsize, phnum = header[5], header[9], header[10]
    expected_ph_size = struct.calcsize(ph_fmt)
    if phentsize < expected_ph_size or phoff + phentsize * phnum > len(raw):
        raise ValueError("ELF program header 區段不完整")

    loads: list[tuple[int, int, int]] = []
    dynamic: tuple[int, int] | None = None
    for index in range(phnum):
        values = struct.unpack_from(ph_fmt, raw, phoff + index * phentsize)
        if bits == 64:
            p_type, _flags, p_offset, p_vaddr, _paddr, p_filesz, _memsz, _align = values
        else:
            p_type, p_offset, p_vaddr, _paddr, p_filesz, _memsz, _flags, _align = values
        if p_offset + p_filesz > len(raw):
            raise ValueError("ELF program segment 超出檔案範圍")
        if p_type == PT_LOAD:
            loads.append((p_vaddr, p_offset, p_filesz))
        elif p_type == PT_DYNAMIC:
            dynamic = (p_offset, p_filesz)

    if dynamic is None:
        return ElfInfo(bits, machine, elf_type, (), None, None, None)

    entries: list[tuple[int, int]] = []
    dyn_size = struct.calcsize(dyn_fmt)
    dyn_offset, dyn_length = dynamic
    for offset in range(dyn_offset, dyn_offset + dyn_length - dyn_size + 1, dyn_size):
        tag, value = struct.unpack_from(dyn_fmt, raw, offset)
        if tag == DT_NULL:
            break
        entries.append((tag, value))

    strtab_vaddr = next((value for tag, value in entries if tag == DT_STRTAB), None)
    strtab_size = next((value for tag, value in entries if tag == DT_STRSZ), None)
    strings = b""
    if strtab_vaddr is not None:
        for vaddr, file_offset, file_size in loads:
            if vaddr <= strtab_vaddr < vaddr + file_size:
                start = file_offset + (strtab_vaddr - vaddr)
                available = file_size - (strtab_vaddr - vaddr)
                length = min(strtab_size or available, available)
                strings = raw[start:start + length]
                break

    def tag_string(tag_id: int) -> str | None:
        value = next((value for tag, value in entries if tag == tag_id), None)
        result = _cstring(strings, value) if value is not None else ""
        return result or None

    needed = tuple(
        value for tag, offset in entries
        if tag == DT_NEEDED and (value := _cstring(strings, offset))
    )
    return ElfInfo(bits, machine, elf_type, needed, tag_string(DT_SONAME),
                   tag_string(DT_RPATH), tag_string(DT_RUNPATH))


def expected_machine() -> int | None:
    machine = platform.machine().lower()
    if machine in ("aarch64", "arm64"):
        return EM_AARCH64
    if machine.startswith("arm"):
        return EM_ARM
    if machine in ("x86_64", "amd64"):
        return EM_X86_64
    if machine in ("i386", "i686", "x86"):
        return EM_386
    return None


def inspect_library(path: str | os.PathLike[str], *, python_extension: bool = False) -> tuple[ElfInfo, list[str]]:
    info = read_elf(path)
    warnings: list[str] = []
    expected = expected_machine()
    if info.elf_type != ET_DYN:
        warnings.append("檔案不是 ET_DYN 動態函式庫")
    if expected is not None and info.machine != expected:
        warnings.append(f"CPU ABI 不符：檔案 e_machine={info.machine}，裝置預期={expected}")
    if expected is not None and info.bits != (64 if expected in (EM_AARCH64, EM_X86_64) else 32):
        warnings.append(f"ELF 位元數與目前裝置架構不符：{info.bits}-bit")
    if python_extension:
        suffixes = tuple(importlib.machinery.EXTENSION_SUFFIXES)
        name = Path(path).name
        if not any(name.endswith(suffix) for suffix in suffixes):
            warnings.append("檔名沒有目前 Python 的擴充模組 ABI 後綴；此 .so 不保證能直接 import")
    search_dirs = [Path(path).parent, Path(os.environ.get("PREFIX", sys.prefix)) / "lib", Path("/system/lib64"), Path("/vendor/lib64"), Path("/system/lib"), Path("/vendor/lib")]
    search_dirs.extend(Path(item) for item in os.environ.get("LD_LIBRARY_PATH", "").split(os.pathsep) if item)
    missing = [name for name in info.needed if not any((directory / name).exists() for directory in search_dirs)]
    if missing:
        warnings.append("找不到動態相依庫：" + ", ".join(missing))
    return info, warnings


def _prefix() -> Path:
    return Path(os.environ.get("PREFIX", sys.prefix))


def doctor() -> int:
    print(f"裝置架構：{platform.machine()}")
    print(f"Python：{sys.version.split()[0]}")
    print(f"Python SOABI：{sysconfig.get_config_var('SOABI') or '未知'}")
    print(f"Python 擴充後綴：{sysconfig.get_config_var('EXT_SUFFIX') or '未知'}")
    print(f"Termux PREFIX：{_prefix()}")
    missing = []
    for tool in ("clang", "make", "pkg-config", "readelf", "rustc", "cargo", "cmake", "ninja"):
        location = shutil.which(tool)
        print(f"{tool}: {location or '尚未安裝'}")
        if location is None:
            missing.append(tool)
    return 0 if not missing else 1


def prepare(kind: str, dry_run: bool = False) -> int:
    packages = TOOLCHAINS[kind]
    command = ["pkg", "install", "-y", *packages]
    pkg_path = shutil.which("pkg")
    if pkg_path is None:
        print("找不到 Termux pkg；請先完成 DroidPy Python／Termux 環境初始化。", file=sys.stderr)
        return 2
    print("準備 Android 原生建置工具：" + "、".join(packages))
    if dry_run:
        print("執行命令：pkg update -y && " + " ".join(command))
        return 0
    # DroidPy routes app-private shell launchers through Android system sh.
    def run_pkg(*arguments: str) -> subprocess.CompletedProcess:
        return subprocess.run(["/system/bin/sh", pkg_path, *arguments], check=False)
    update = run_pkg("update", "-y")
    if update.returncode != 0:
        return update.returncode
    return run_pkg("install", "-y", *packages).returncode


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(prog="droidpy-native")
    sub = parser.add_subparsers(dest="action", required=True)
    sub.add_parser("doctor", help="檢查原生工具鏈與 Python ABI")
    prep = sub.add_parser("prepare", help="自動安裝原生編譯工具")
    prep.add_argument("kind", choices=tuple(TOOLCHAINS))
    prep.add_argument("--dry-run", action="store_true")
    inspect = sub.add_parser("inspect", help="靜態檢查 .so 的 ELF／ABI／動態相依")
    inspect.add_argument("path")
    inspect.add_argument("--python-extension", action="store_true", help="另外驗證目前 Python 的擴充模組檔名 ABI 後綴")
    args = parser.parse_args(argv)
    if args.action == "doctor":
        return doctor()
    if args.action == "prepare":
        return prepare(args.kind, args.dry_run)
    try:
        info, warnings = inspect_library(args.path, python_extension=args.python_extension)
    except (OSError, ValueError) as error:
        print(f"無法檢查：{error}", file=sys.stderr)
        return 2
    machine_names = {EM_AARCH64: "AArch64", EM_ARM: "ARM", EM_X86_64: "x86_64", EM_386: "x86"}
    print(f"ELF：{info.bits}-bit {machine_names.get(info.machine, 'machine ' + str(info.machine))}")
    print(f"目前 Python SOABI：{sysconfig.get_config_var('SOABI') or '未知'}")
    print(f"Python 擴充模組後綴：{sysconfig.get_config_var('EXT_SUFFIX') or '未知'}")
    print(f"類型：{'共享函式庫' if info.elf_type == ET_DYN else '非共享函式庫'}")
    print(f"SONAME：{info.soname or '未提供'}")
    print("DT_NEEDED：" + (", ".join(info.needed) if info.needed else "無"))
    if info.rpath:
        print("RPATH：" + info.rpath)
    if info.runpath:
        print("RUNPATH：" + info.runpath)
    for warning in warnings:
        print("注意：" + warning)
    return 1 if warnings else 0


if __name__ == "__main__":
    raise SystemExit(main())
