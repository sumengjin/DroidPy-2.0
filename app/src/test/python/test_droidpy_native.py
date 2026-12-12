from __future__ import annotations

import struct
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import droidpy_native


def make_elf64_aarch64(*, machine: int = droidpy_native.EM_AARCH64, elf_type: int = droidpy_native.ET_DYN) -> bytes:
    """Build a tiny ELF64 fixture with PT_LOAD, PT_DYNAMIC and DT_NEEDED."""
    data = bytearray(0x400)
    ident = b"\x7fELF" + bytes((2, 1, 1)) + bytes(9)
    header = struct.pack(
        "<16sHHIQQQIHHHHHH", ident, elf_type, machine, 1, 0, 64, 0, 0,
        64, 56, 2, 0, 0, 0,
    )
    data[:len(header)] = header
    load = struct.pack("<IIQQQQQQ", droidpy_native.PT_LOAD, 4, 0x100, 0x1000, 0, 0x300, 0x300, 0x1000)
    dynamic = struct.pack("<IIQQQQQQ", droidpy_native.PT_DYNAMIC, 4, 0x180, 0x1080, 0, 0x60, 0x60, 8)
    data[64:120] = load
    data[120:176] = dynamic
    strings = b"\0libc.so\0libandroid-support.so\0libsample.so\0"
    data[0x240:0x240 + len(strings)] = strings
    tags = [
        (droidpy_native.DT_STRTAB, 0x1140),
        (droidpy_native.DT_STRSZ, len(strings)),
        (droidpy_native.DT_NEEDED, 1),
        (droidpy_native.DT_NEEDED, 9),
        (droidpy_native.DT_SONAME, 31),
        (droidpy_native.DT_NULL, 0),
    ]
    for index, pair in enumerate(tags):
        struct.pack_into("<qQ", data, 0x180 + index * 16, *pair)
    return bytes(data)


class NativeElfInspectionTests(unittest.TestCase):
    def write_fixture(self, payload: bytes) -> Path:
        temp = tempfile.NamedTemporaryFile(delete=False, suffix=".so")
        temp.write(payload)
        temp.close()
        self.addCleanup(Path(temp.name).unlink, missing_ok=True)
        return Path(temp.name)

    def test_reads_aarch64_shared_library_and_dynamic_dependencies(self):
        path = self.write_fixture(make_elf64_aarch64())
        info = droidpy_native.read_elf(path)
        self.assertEqual(info.bits, 64)
        self.assertEqual(info.machine, droidpy_native.EM_AARCH64)
        self.assertEqual(info.elf_type, droidpy_native.ET_DYN)
        self.assertEqual(info.needed, ("libc.so", "libandroid-support.so"))
        self.assertEqual(info.soname, "libsample.so")

    def test_rejects_non_elf_file(self):
        path = self.write_fixture(b"not an ELF shared library")
        with self.assertRaisesRegex(ValueError, "不是 ELF"):
            droidpy_native.read_elf(path)

    def test_detects_wrong_cpu_abi(self):
        path = self.write_fixture(make_elf64_aarch64(machine=droidpy_native.EM_X86_64))
        with mock.patch.object(droidpy_native, "expected_machine", return_value=droidpy_native.EM_AARCH64):
            _info, warnings = droidpy_native.inspect_library(path)
        self.assertTrue(any("CPU ABI 不符" in warning for warning in warnings))

    def test_detects_non_shared_elf_object(self):
        path = self.write_fixture(make_elf64_aarch64(elf_type=2))
        with mock.patch.object(droidpy_native, "expected_machine", return_value=droidpy_native.EM_AARCH64):
            _info, warnings = droidpy_native.inspect_library(path)
        self.assertTrue(any("不是 ET_DYN" in warning for warning in warnings))

    def test_python_extension_mode_checks_interpreter_abi_suffix(self):
        path = self.write_fixture(make_elf64_aarch64())
        with mock.patch.object(droidpy_native, "expected_machine", return_value=droidpy_native.EM_AARCH64):
            with mock.patch.object(droidpy_native.importlib.machinery, "EXTENSION_SUFFIXES", [".cpython-test.so"]):
                _info, warnings = droidpy_native.inspect_library(path, python_extension=True)
        self.assertTrue(any("Python 的擴充模組 ABI 後綴" in warning for warning in warnings))

    def test_toolchain_prepare_uses_system_shell_for_pkg_wrapper(self):
        completed = __import__("subprocess").CompletedProcess(args=[], returncode=0)
        with mock.patch.object(droidpy_native.shutil, "which", return_value="/private/.droidpy_bin/pkg"):
            with mock.patch.object(droidpy_native.subprocess, "run", side_effect=[completed, completed]) as run:
                self.assertEqual(droidpy_native.prepare("rust"), 0)
        self.assertEqual(run.call_args_list[0].args[0], ["/system/bin/sh", "/private/.droidpy_bin/pkg", "update", "-y"])
        self.assertEqual(run.call_args_list[1].args[0][:5], ["/system/bin/sh", "/private/.droidpy_bin/pkg", "install", "-y", "rust"])

    def test_toolchain_prepare_dry_run_does_not_execute_pkg(self):
        with mock.patch.object(droidpy_native.shutil, "which", return_value="/usr/bin/pkg"):
            with mock.patch.object(droidpy_native.subprocess, "run") as run:
                self.assertEqual(droidpy_native.prepare("rust", dry_run=True), 0)
                run.assert_not_called()


if __name__ == "__main__":
    unittest.main()
