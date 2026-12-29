#!/usr/bin/env python3
"""Static DEX symbol inventory, not a verifier, loader, or compatibility verdict."""
import argparse
import json
import re
import struct
import zipfile
from pathlib import Path

PREFIXES = ("Leu/kanade/tachiyomi/", "Luy/kohesive/injekt/", "Lorg/jsoup/",
            "Lokhttp3/", "Lrx/", "Lkotlinx/serialization/")
MAX_DEX = 32 * 1024 * 1024
MAX_TOTAL = 128 * 1024 * 1024
MAX_ARCHIVE = 128 * 1024 * 1024


def tracked(descriptor):
    return descriptor.lstrip("[").startswith(PREFIXES)


class Dex:
    def __init__(self, data):
        self.data = data
        if (len(data) < 112 or not re.fullmatch(rb"dex\n0(?:35|37|38|39|40)\x00", data[:8])
                or self.u32(32) != len(data) or self.u32(36) != 112
                or self.u32(40) != 0x12345678):
            raise ValueError("Unsupported or malformed DEX header")
        self.strings = self.table(56, 4, 1_000_000)
        self.types = self.table(64, 4, 65536)
        self.protos = self.table(72, 12, 65536)
        self.fields = self.table(80, 8, 65536)
        self.methods = self.table(88, 8, 65536)
        self.classes = self.table(96, 32, 65536)
        self.string_cache = {}
        self.type_cache = {}
        self.proto_cache = {}

    def unpack(self, fmt, offset):
        size = struct.calcsize(fmt)
        if offset < 0 or offset + size > len(self.data):
            raise ValueError("DEX offset out of bounds")
        return struct.unpack_from(fmt, self.data, offset)

    def u32(self, offset):
        return self.unpack("<I", offset)[0]

    def table(self, header_offset, width, max_count):
        count, start = self.unpack("<II", header_offset)
        if count > max_count or (count and start < 112) or start + count * width > len(self.data):
            raise ValueError("DEX table out of bounds")
        return count, start, width

    def entry(self, table, index):
        count, start, width = table
        if not 0 <= index < count:
            raise ValueError("DEX index out of bounds")
        return start + index * width

    def uleb(self, pos):
        result = 0
        for i in range(5):
            if pos >= len(self.data):
                raise ValueError("Truncated ULEB128")
            byte = self.data[pos]
            pos += 1
            if i == 4 and byte > 15:
                raise ValueError("ULEB128 overflow")
            result |= (byte & 127) << (7 * i)
            if byte < 128:
                return result, pos
        raise ValueError("Invalid ULEB128")

    def string(self, index):
        if index not in self.string_cache:
            start = self.u32(self.entry(self.strings, index))
            _, start = self.uleb(start)
            end = self.data.find(b"\0", start, min(len(self.data), start + 4096))
            if end < 0:
                raise ValueError("Unterminated or oversized symbol")
            # Preserve non-ASCII byte identity (DEX uses modified UTF-8). No lossy matching.
            self.string_cache[index] = self.data[start:end].decode("utf-8", errors="surrogateescape")
        return self.string_cache[index]

    def type(self, index):
        if index not in self.type_cache:
            self.type_cache[index] = self.string(self.u32(self.entry(self.types, index)))
        return self.type_cache[index]

    def type_list(self, offset):
        if offset == 0:
            return ()
        count = self.u32(offset)
        if count > 1024 or offset + 4 + count * 2 > len(self.data):
            raise ValueError("DEX type list out of bounds")
        return tuple(self.type(self.unpack("<H", offset + 4 + 2 * i)[0]) for i in range(count))

    def proto(self, index):
        if index not in self.proto_cache:
            _, return_type, params = self.unpack("<III", self.entry(self.protos, index))
            self.proto_cache[index] = "(" + "".join(self.type_list(params)) + ")" + self.type(return_type)
        return self.proto_cache[index]

    def field(self, index):
        owner, field_type, name = self.unpack("<HHI", self.entry(self.fields, index))
        return self.type(owner), self.string(name), self.type(field_type)

    def method(self, index):
        owner, proto, name = self.unpack("<HHI", self.entry(self.methods, index))
        return self.type(owner), self.string(name), self.proto(proto)

    def definitions(self):
        for i in range(self.classes[0]):
            c, _, parent, interfaces, _, _, data_pos, _ = self.unpack("<8I", self.entry(self.classes, i))
            owner = self.type(c)
            parents = (() if parent == 0xffffffff else (self.type(parent),)) + self.type_list(interfaces)
            fields, methods = set(), set()
            if data_pos:
                sizes = []
                for _ in range(4):
                    n, data_pos = self.uleb(data_pos)
                    if n > 65536:
                        raise ValueError("DEX class member count exceeded")
                    sizes.append(n)
                for group, count in enumerate(sizes):
                    index = 0
                    for _ in range(count):
                        delta, data_pos = self.uleb(data_pos)
                        index += delta
                        _, data_pos = self.uleb(data_pos)  # access flags
                        if group >= 2:
                            _, data_pos = self.uleb(data_pos)  # code offset, never read
                            member = self.method(index)
                            target = methods
                        else:
                            member = self.field(index)
                            target = fields
                        if member[0] != owner:
                            raise ValueError("DEX declaration owner mismatch")
                        target.add(member[1:])
            yield owner, (parents, fields, methods)

    def references(self):
        return ({self.type(i).lstrip("[") for i in range(self.types[0]) if tracked(self.type(i))},
                {m for i in range(self.fields[0]) if tracked((m := self.field(i))[0])},
                {m for i in range(self.methods[0]) if tracked((m := self.method(i))[0])})


def dex_files(path):
    path = Path(path)
    if not path.is_file() or path.stat().st_size > MAX_ARCHIVE:
        raise ValueError("Missing or oversized input")
    if path.suffix.lower() == ".dex":
        if path.stat().st_size > MAX_DEX:
            raise ValueError("Oversized DEX")
        yield Dex(path.read_bytes())
        return
    with zipfile.ZipFile(path) as archive:
        entries = [entry for entry in archive.infolist() if re.fullmatch(r"classes(?:[2-9]|[1-9][0-9]+)?\.dex", entry.filename)]
        if (not entries or len(entries) > 24 or len({e.filename for e in entries}) != len(entries)
                or sum(e.file_size for e in entries) > MAX_TOTAL):
            raise ValueError("Missing, duplicate or oversized DEX inventory")
        for entry in entries:
            if entry.file_size > MAX_DEX:
                raise ValueError("Oversized DEX member")
            with archive.open(entry) as stream:
                data = stream.read(MAX_DEX + 1)
                if len(data) != entry.file_size or len(data) > MAX_DEX:
                    raise ValueError("Invalid DEX member size")
                yield Dex(data)


def inventory(path):
    definitions = {}
    refs = [set(), set(), set()]
    for dex in dex_files(path):
        for owner, value in dex.definitions():
            if owner in definitions:
                raise ValueError("Duplicate DEX class declaration")
            definitions[owner] = value
        for combined, new in zip(refs, dex.references()):
            combined.update(new)
    return definitions, refs


def resolves(definitions, member, kind):
    owner, name, descriptor = member
    pending = [owner]
    visited = set()
    while pending:
        current = pending.pop()
        if current in visited:
            continue
        visited.add(current)
        data = definitions.get(current)
        if data is not None:
            parents, fields, methods = data
            if (name, descriptor) in (fields if kind == 1 else methods):
                return True
            if name not in ("<init>", "<clinit>"):
                pending.extend(parents)
    return False


def audit(host, candidate):
    definitions, _ = inventory(host)
    own, refs = inventory(candidate)
    overlap = sorted(c for c in own if tracked(c) and c in definitions)
    # Treat candidate-provided definitions separately; never count them as host support.
    classes = {c for c in refs[0] if c not in own}
    fields = {m for m in refs[1] if m[0] not in own}
    methods = {m for m in refs[2] if m[0] not in own}
    missing_classes = sorted(c for c in classes if c not in definitions)
    missing_fields = sorted("->".join((m[0], m[1] + ":" + m[2])) for m in fields if not resolves(definitions, m, 1))
    missing_methods = sorted("->".join((m[0], m[1] + m[2])) for m in methods if not resolves(definitions, m, 2))
    return {
        "scope": list(PREFIXES), "executionAuthorized": False,
        "checked": {"classes": len(classes), "fields": len(fields), "methods": len(methods)},
        "unresolved": {"classes": missing_classes, "fields": missing_fields, "methods": missing_methods},
        "hostClassCollisions": overlap,
        "note": "Static symbol inventory only. Access, invoke opcode, behavioral, reflection, platform and other dependencies are not verified.",
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("host_apk", type=Path)
    parser.add_argument("candidate_apk_or_dex", type=Path)
    args = parser.parse_args()
    print(json.dumps(audit(args.host_apk, args.candidate_apk_or_dex), indent=2, ensure_ascii=True))
