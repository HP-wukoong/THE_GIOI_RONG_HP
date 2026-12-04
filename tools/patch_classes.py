#!/usr/bin/env python3
"""Vá bytecode game Thế Giới Rồng (J2ME, class file v45) để gắn hook của bản HP.

Chỉ đổi chỉ số constant-pool trong lệnh invoke / thay đúng số byte, nên không
làm lệch offset nhảy (class v45 không có StackMapTable).

Dùng:  python3 patch_classes.py <thư_mục_class_gốc> <thư_mục_ra>
"""
import os
import struct
import sys

HOOK = "vn/hp/tgr/core/Hook"

# (lớp, phương thức hoặc None = mọi phương thức, owner, name, desc gốc,
#  owner mới, name mới, desc mới, opcode mới hoặc None = giữ nguyên)
CALL_RULES = [
    # Tải tài nguyên: getClass().getResourceAsStream(...) -> Hook.res(Class,String)
    ("*", None, "java/lang/Class", "getResourceAsStream", "(Ljava/lang/String;)Ljava/io/InputStream;",
     HOOK, "res", "(Ljava/lang/Class;Ljava/lang/String;)Ljava/io/InputStream;", 0xB8),
    # Bỏ kiểm tra chống giả lập của bản crack (b.g() tự thoát game)
    ("b", "run", "b", "g", "()V", HOOK, "skip", "(Ljava/lang/Object;)V", 0xB8),
    # Nhịp khung hình b.b(int): cho phép tạm dừng + áp thông số trên luồng game
    ("b", "b(I)V", "java/lang/Thread", "sleep", "(J)V", HOOK, "sleep", "(J)V", None),
    # Quái chết (o.b(int,int)): rơi đồ x.a(o) và cộng EXP t.a(int,boolean)
    ("o", "b(II)Z", "x", "a", "(Lo;)V", HOOK, "loot", "(Ljava/lang/Object;Ljava/lang/Object;)V", 0xB8),
    ("o", "b(II)Z", "t", "a", "(IZ)V", HOOK, "exp", "(Ljava/lang/Object;IZ)V", 0xB8),
    # Hộp thoại mua qua SMS của bản crack ("Nhận ngay... Craker:Matran999 Đã gửi...") -> bỏ hẳn,
    # coi như đã đồng ý (miễn phí): d.a(chỉ số, mã, giá, loại) luôn trả true, không hiện gì.
    ("*", None, "d", "a", "(ILjava/lang/String;II)Z", HOOK, "sms", "(Ljava/lang/Object;ILjava/lang/String;II)Z", 0xB8),
    # Nhặt đồ dưới đất (d.a(...)): t.a(id, loại, số lượng, hiện chữ)
    ("d", "a(IIIILo;ZLaa;I)Lo;", "t", "a", "(IIIZ)Z", HOOK, "pickup", "(Ljava/lang/Object;IIIZ)Z", 0xB8),
]

# Đổi chữ thương hiệu của bản crack sang chủ sở hữu bản HP
STRING_RULES = {
    "OPENITVN.NET": "Ho\u00e0i Ph\u00fac",
    "Matran999@Gmail.com": "B\u1ea3n HP - Ho\u00e0i Ph\u00fac",
}

# Thay một đoạn bên trong hằng chuỗi (mọi chuỗi có chứa đoạn đó)
SUBSTRING_RULES = {
    "Matran999": "Ho\u00e0i Ph\u00fac",
}

SLOT_RULES = []

# Thay "sipush N; putstatic <lớp>.<trường>" bằng "invokestatic Hook.<m>()S; putstatic ..."
# -> kích thước màn game (b.j x b.k) lấy theo màn điện thoại thay vì cố định 320x240.
SIPUSH_RULES = []  # thử màn rộng: bản đồ bị lệch, hộp thoại mất -> giữ 320x240

OPLEN = {}
for op in range(256):
    OPLEN[op] = 1
for op in (0x10, 0x12, 0x15, 0x16, 0x17, 0x18, 0x19, 0x36, 0x37, 0x38, 0x39, 0x3A, 0xA9, 0xBC):
    OPLEN[op] = 2
for op in (0x11, 0x13, 0x14, 0x84, 0x99, 0x9A, 0x9B, 0x9C, 0x9D, 0x9E, 0x9F, 0xA0, 0xA1, 0xA2, 0xA3,
           0xA4, 0xA5, 0xA6, 0xA7, 0xA8, 0xB2, 0xB3, 0xB4, 0xB5, 0xB6, 0xB7, 0xB8, 0xBB, 0xBD, 0xC0,
           0xC1, 0xC6, 0xC7):
    OPLEN[op] = 3
OPLEN[0xC5] = 4
for op in (0xB9, 0xC8, 0xC9):
    OPLEN[op] = 5


class ClassFile:
    def __init__(self, data):
        self.data = data
        self.cp = [None]
        self.off = [None]
        p = 10
        count = struct.unpack(">H", data[8:10])[0]
        i = 1
        while i < count:
            tag = data[p]
            self.off.append(p)
            if tag == 1:
                ln = struct.unpack(">H", data[p + 1:p + 3])[0]
                self.cp.append((1, data[p + 3:p + 3 + ln].decode("utf-8", "replace")))
                p += 3 + ln
            elif tag in (3, 4):
                self.cp.append((tag, data[p + 1:p + 5])); p += 5
            elif tag in (5, 6):
                self.cp.append((tag, data[p + 1:p + 9])); p += 9
                self.cp.append(None); self.off.append(None); i += 1
            elif tag in (7, 8):
                self.cp.append((tag, struct.unpack(">H", data[p + 1:p + 3])[0])); p += 3
            elif tag in (9, 10, 11, 12):
                self.cp.append((tag,) + struct.unpack(">HH", data[p + 1:p + 5])); p += 5
            else:
                raise ValueError("tag lạ %d" % tag)
            i += 1
        self.cp_end = p
        self.new_entries = b""

    def utf(self, i):
        return self.cp[i][1]

    def class_name(self, i):
        return self.utf(self.cp[i][1])

    def ref(self, i):
        e = self.cp[i]
        if not e or e[0] not in (9, 10, 11):
            return None
        nt = self.cp[e[2]]
        return self.class_name(e[1]), self.utf(nt[1]), self.utf(nt[2])

    def _add(self, entry, raw):
        self.cp.append(entry)
        self.new_entries += raw
        return len(self.cp) - 1

    def add_utf(self, s):
        for i, e in enumerate(self.cp):
            if e and e[0] == 1 and e[1] == s:
                return i
        b = s.encode("utf-8")
        return self._add((1, s), bytes([1]) + struct.pack(">H", len(b)) + b)

    def add_class(self, name):
        u = self.add_utf(name)
        for i, e in enumerate(self.cp):
            if e and e[0] == 7 and e[1] == u:
                return i
        return self._add((7, u), bytes([7]) + struct.pack(">H", u))

    def add_methodref(self, owner, name, desc):
        c = self.add_class(owner)
        n = self.add_utf(name)
        d = self.add_utf(desc)
        nt = None
        for i, e in enumerate(self.cp):
            if e and e[0] == 12 and e[1] == n and e[2] == d:
                nt = i
        if nt is None:
            nt = self._add((12, n, d), bytes([12]) + struct.pack(">HH", n, d))
        for i, e in enumerate(self.cp):
            if e and e[0] == 10 and e[1] == c and e[2] == nt:
                return i
        return self._add((10, c, nt), bytes([10]) + struct.pack(">HH", c, nt))

    def methods(self):
        """Trả về list (name, desc, code_offset, code_len) — offset tuyệt đối trong data."""
        d = self.data
        p = self.cp_end + 6
        icount = struct.unpack(">H", d[p:p + 2])[0]
        p += 2 + 2 * icount

        def skip_members(p):
            out = []
            n = struct.unpack(">H", d[p:p + 2])[0]
            p += 2
            for _ in range(n):
                name = self.utf(struct.unpack(">H", d[p + 2:p + 4])[0])
                desc = self.utf(struct.unpack(">H", d[p + 4:p + 6])[0])
                ac = struct.unpack(">H", d[p + 6:p + 8])[0]
                p += 8
                for _ in range(ac):
                    an = self.utf(struct.unpack(">H", d[p:p + 2])[0])
                    al = struct.unpack(">I", d[p + 2:p + 6])[0]
                    if an == "Code":
                        clen = struct.unpack(">I", d[p + 10:p + 14])[0]
                        out.append((name, desc, p + 14, clen))
                    p += 6 + al
            return p, out

        p, _ = skip_members(p)
        p, ms = skip_members(p)
        return ms


def walk(code, start, length):
    pc = 0
    while pc < length:
        op = code[start + pc]
        if op == 0xAA:  # tableswitch
            q = pc + 1 + ((4 - (pc + 1) % 4) % 4)
            lo, hi = struct.unpack(">ii", bytes(code[start + q + 4:start + q + 12]))
            n = q + 12 + 4 * (hi - lo + 1) - pc
        elif op == 0xAB:  # lookupswitch
            q = pc + 1 + ((4 - (pc + 1) % 4) % 4)
            npairs = struct.unpack(">i", bytes(code[start + q + 4:start + q + 8]))[0]
            n = q + 8 + 8 * npairs - pc
        elif op == 0xC4:  # wide
            n = 6 if code[start + pc + 1] == 0x84 else 4
        else:
            n = OPLEN[op]
        yield pc, op
        pc += n


def patch_class(name, data, log):
    cf = ClassFile(data)
    buf = bytearray(data)
    changed = 0
    methods = cf.methods()
    for (cls, meth, owner, mname, desc, nowner, nname, ndesc, nop) in CALL_RULES:
        if cls != "*" and cls != name:
            continue
        target = None
        for mn, md, off, ln in methods:
            if meth and mn != meth and mn + md != meth:
                continue
            for pc, op in walk(buf, off, ln):
                if op in (0xB6, 0xB7, 0xB8):
                    idx = struct.unpack(">H", buf[off + pc + 1:off + pc + 3])[0]
                    if cf.ref(idx) == (owner, mname, desc):
                        if target is None:
                            target = cf.add_methodref(nowner, nname, ndesc)
                        if nop is not None:
                            buf[off + pc] = nop
                        buf[off + pc + 1:off + pc + 3] = struct.pack(">H", target)
                        changed += 1
                        log.append("%s.%s: %s.%s%s -> %s.%s" % (name, mn, owner, mname, desc, nname.split('/')[-1], ndesc))
    for (cls, meth, field, hook) in SLOT_RULES:
        if cls != name:
            continue
        for mn, md, off, ln in methods:
            if mn != meth:
                continue
            for pc, op in walk(buf, off, ln):
                if op == 0x08 and buf[off + pc + 1] == 0xB3:  # iconst_5; putstatic
                    idx = struct.unpack(">H", buf[off + pc + 2:off + pc + 4])[0]
                    e = cf.cp[idx]
                    if e and e[0] == 9:
                        nt = cf.cp[e[2]]
                        if cf.class_name(e[1]) == "q" and cf.utf(nt[1]) == field:
                            m = cf.add_methodref(HOOK, hook, "()V")
                            buf[off + pc:off + pc + 4] = bytes([0xB8]) + struct.pack(">H", m) + bytes([0x00])
                            changed += 1
                            log.append("%s.%s: iconst_5/putstatic %s -> Hook.%s()" % (name, mn, field, hook))
                            break
    for (cls, val, fcls, field, hook) in SIPUSH_RULES:
        if cls != name:
            continue
        for mn, md, off, ln in methods:
            for pc, op in walk(buf, off, ln):
                if op == 0x11 and struct.unpack(">h", buf[off + pc + 1:off + pc + 3])[0] == val \
                        and buf[off + pc + 3] == 0xB3:
                    idx = struct.unpack(">H", buf[off + pc + 4:off + pc + 6])[0]
                    e = cf.cp[idx]
                    if e and e[0] == 9 and cf.class_name(e[1]) == fcls and cf.utf(cf.cp[e[2]][1]) == field:
                        m = cf.add_methodref(HOOK, hook, "()S")
                        buf[off + pc:off + pc + 3] = bytes([0xB8]) + struct.pack(">H", m)
                        changed += 1
                        log.append("%s.%s: sipush %d -> Hook.%s() cho %s.%s" % (name, mn, val, hook, fcls, field))
    for i, e in enumerate(list(cf.cp)):
        if e and e[0] == 8:
            txt = cf.utf(e[1])
            new = STRING_RULES.get(txt)
            if new is None and any(k in txt for k in SUBSTRING_RULES):
                new = txt
                for k, v in SUBSTRING_RULES.items():
                    new = new.replace(k, v)
            if new is not None and i < len(cf.off):
                STRING_RULES.setdefault(txt, new)
                u = cf.add_utf(new)
                o = cf.off[i]
                buf[o + 1:o + 3] = struct.pack(">H", u)
                changed += 1
                log.append("%s: chuỗi %r -> %r" % (name, txt, STRING_RULES[txt]))
    if not changed:
        return None
    count = len(cf.cp)
    out = bytes(buf[:8]) + struct.pack(">H", count) + bytes(buf[10:cf.cp_end]) + cf.new_entries + bytes(buf[cf.cp_end:])
    return out


def main():
    src, dst = sys.argv[1], sys.argv[2]
    log = []
    total = 0
    for root, _, files in os.walk(src):
        for f in files:
            if not f.endswith(".class"):
                continue
            rel = os.path.relpath(os.path.join(root, f), src)
            with open(os.path.join(root, f), "rb") as fh:
                data = fh.read()
            name = rel[:-6].replace(os.sep, "/")
            out = patch_class(name, data, log)
            os.makedirs(os.path.dirname(os.path.join(dst, rel)) or dst, exist_ok=True)
            with open(os.path.join(dst, rel), "wb") as fh:
                fh.write(out if out else data)
            if out:
                total += 1
    for line in log:
        print(line)
    print("Đã vá %d lớp, %d điểm" % (total, len(log)))


if __name__ == "__main__":
    main()
