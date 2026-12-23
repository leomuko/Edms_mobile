#!/usr/bin/env python3
"""Generates the invented sample files for core:data-fake and writes them as Kotlin source
(src/commonMain/kotlin/com/edmsplus/mobile/core/datafake/SampleAssets.kt). Standard library only.

Run:  python3 core/data-fake/tools/generate_samples.py
Resources are embedded as Base64 strings so they work on Android, iOS and in host tests without a
resource system. All content is invented."""
import base64, math, os, struct, zlib

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "commonMain", "kotlin", "com", "edmsplus", "mobile", "core", "datafake", "SampleAssets.kt")

# ---------------------------------------------------------------- PDF
def esc(s): return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")

class Page:
    def __init__(self): self.ops = []; self.text = []
    def t(self, x, y, s, size=11, bold=False):
        self.ops.append(f"BT /{'F2' if bold else 'F1'} {size} Tf {x} {y} Td ({esc(s)}) Tj ET"); self.text.append(s)
    def line(self, x1, y1, x2, y2, w=0.6):
        self.ops.append(f"{w} w {x1} {y1} m {x2} {y2} l S")
    def rect(self, x, y, w, h, fill=None):
        if fill: self.ops.append(f"{fill} rg {x} {y} {w} {h} re f 0 g")
        else: self.ops.append(f"0.6 w {x} {y} {w} {h} re S")

def wrap(s, n):
    words, lines, cur = s.split(), [], ""
    for w in words:
        if len(cur) + len(w) + 1 > n and cur: lines.append(cur); cur = w
        else: cur = (cur + " " + w).strip()
    if cur: lines.append(cur)
    return lines

def build_pdf(pages):
    objs = []
    def add(b): objs.append(b); return len(objs)
    cat = add(b""); pages_id = add(b"")
    f1 = add(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")
    f2 = add(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>")
    kids = []
    for p in pages:
        stream = "\n".join(p.ops).encode("latin-1")
        c = add(b"<< /Length %d >>\nstream\n" % len(stream) + stream + b"\nendstream")
        pg = add(f"<< /Type /Page /Parent {pages_id} 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 {f1} 0 R /F2 {f2} 0 R >> >> /Contents {c} 0 R >>".encode())
        kids.append(pg)
    objs[cat - 1] = f"<< /Type /Catalog /Pages {pages_id} 0 R >>".encode()
    objs[pages_id - 1] = f"<< /Type /Pages /Kids [{' '.join(f'{k} 0 R' for k in kids)}] /Count {len(kids)} >>".encode()
    out = bytearray(b"%PDF-1.4\n"); offs = []
    for i, o in enumerate(objs, 1):
        offs.append(len(out)); out += f"{i} 0 obj\n".encode() + o + b"\nendobj\n"
    x = len(out)
    out += f"xref\n0 {len(objs)+1}\n0000000000 65535 f \n".encode()
    for o in offs: out += f"{o:010d} 00000 n \n".encode()
    out += f"trailer\n<< /Size {len(objs)+1} /Root {cat} 0 R >>\nstartxref\n{x}\n%%EOF\n".encode()
    return bytes(out)

def para(p, y, text, size=11, lead=15, n=86, x=56):
    for l in wrap(text, n): p.t(x, y, l, size); y -= lead
    return y - 6

def header(p, title, n, total):
    p.rect(0, 800, 595, 42, "0.145 0.388 0.922")
    p.ops.append("1 g"); p.t(56, 815, "Northwind Holdings", 13, True); p.ops.append("0 g")
    p.t(56, 40, f"Travel and Expense Policy  |  Version 3.2  |  Page {n} of {total}", 9)
    p.t(56, 760, title, 22, True)

def table(p, x, y, widths, rows, rh=22):
    total = sum(widths)
    for i, row in enumerate(rows):
        if i == 0: p.rect(x, y - rh, total, rh, "0.89 0.92 0.98")
        cx = x
        for w, cell in zip(widths, row):
            p.t(cx + 6, y - 15, cell, 10, i == 0); cx += w
        y -= rh
    top = y + rh * len(rows)
    for i in range(len(rows) + 1): p.line(x, top - rh * i, x + total, top - rh * i)
    cx = x
    for w in widths + [0]:
        p.line(cx, top, cx, y); cx += w
    return y - 16

def policy():
    ps = [Page() for _ in range(6)]
    for i, p in enumerate(ps, 1): p.__init__(); 
    T = 6
    p = ps[0]; header(p, "1. Purpose and scope", 1, T); y = 730
    p.t(56, y, "Policy owner: Finance. Applies to all employees of Northwind Holdings.", 10); y -= 28
    p.t(56, y, "1.1 Why this policy exists", 14, True); y -= 22
    y = para(p, y, "Northwind Holdings asks colleagues to travel when the work needs it. This policy explains what the company pays for, who approves it and how to claim it back, so that no one is out of pocket and spending stays predictable.")
    p.t(56, y, "1.2 Who it applies to", 14, True); y -= 22
    y = para(p, y, "All permanent and fixed-term employees, interns and contractors who travel on company business. Board members follow the same rules and are approved by the Chair.")
    p.t(56, y, "1.3 Principles", 14, True); y -= 22
    for b in ["Travel only when a call or video meeting will not do.", "Book early and choose the lowest reasonable fare.", "Keep every receipt and submit claims within 30 days.", "Ask before you spend if you are unsure."]:
        y = para(p, y, "-  " + b, n=82, x=70)
    p = ps[1]; header(p, "2. Eligibility and booking", 2, T); y = 730
    p.t(56, y, "2.1 Who may book", 14, True); y -= 22
    y = para(p, y, "Employees may book their own travel through the approved travel desk after their manager approves the trip. Contractors book through the project sponsor.")
    p.t(56, y, "2.2 Flights", 14, True); y -= 22
    y = para(p, y, "Economy class is standard for all flights under six hours. Premium economy may be approved for flights over six hours. Business class needs approval from the Chief Operating Officer and is limited to flights over ten hours.")
    p.t(56, y, "2.3 Hotels", 14, True); y -= 22
    y = para(p, y, "Book a standard single room in a hotel close to the meeting location. Use corporate rates where they exist. Extra nights for personal reasons are paid by the traveller.")
    p.t(56, y, "2.4 Ground transport", 14, True); y -= 22
    y = para(p, y, "Use public transport or a shared taxi where it is safe and practical. Car rental needs approval and a named driver with a valid licence. Personal vehicles are reimbursed per kilometre at the published rate.")
    p = ps[2]; header(p, "3. Daily allowances", 3, T); y = 730
    y = para(p, y, "Allowances cover meals and small incidental costs. They are paid per full day away from the home city and are reduced when meals are provided by the host.")
    p.t(56, y, "Table 1. Daily allowance by destination band", 12, True); y -= 14
    y = table(p, 56, y, [150, 110, 110, 113], [["Destination band", "Meals", "Incidentals", "Total per day"], ["Band A: home country", "32.00", "8.00", "40.00"], ["Band B: region", "48.00", "12.00", "60.00"], ["Band C: international", "70.00", "20.00", "90.00"], ["Band D: high cost", "95.00", "25.00", "120.00"]])
    y = para(p, y, "Amounts are in the company reporting currency and reviewed each January. Alcohol, entertainment and personal items are never covered by the allowance.")
    p.t(56, y, "3.1 Part days", 14, True); y -= 22
    y = para(p, y, "Trips shorter than eight hours receive half the daily amount. Overnight trips receive the full amount for each night away.")
    p = ps[3]; header(p, "4. Approvals", 4, T); y = 730
    y = para(p, y, "Every trip needs approval before booking. The approver depends on the estimated total cost of the trip, including flights and accommodation.")
    p.t(56, y, "Table 2. Approval limits", 12, True); y -= 14
    y = table(p, 56, y, [170, 160, 143], [["Estimated cost", "Approver", "Time to respond"], ["Up to 500", "Line manager", "2 working days"], ["501 to 2,500", "Head of department", "3 working days"], ["2,501 to 10,000", "Chief Operating Officer", "5 working days"], ["Over 10,000", "Chief Executive", "5 working days"]])
    p.t(56, y, "4.1 Urgent trips", 14, True); y -= 22
    y = para(p, y, "When a trip cannot wait for approval, the line manager may approve by message. Record the approval in the claim and complete the formal request within three working days.")
    p = ps[4]; header(p, "5. Claiming expenses", 5, T); y = 730
    p.t(56, y, "5.1 What to submit", 14, True); y -= 22
    y = para(p, y, "Submit one claim per trip. Attach an itemised receipt for every cost above 15.00. Use a short note to explain anything unusual, such as a taxi at night or a changed ticket.")
    p.t(56, y, "5.2 Deadlines", 14, True); y -= 22
    y = para(p, y, "Claims must be submitted within 30 days of the end of the trip. Late claims need the approval of the Head of Finance. Claims are paid with the next monthly payroll once approved.")
    p.t(56, y, "5.3 Advances", 14, True); y -= 22
    y = para(p, y, "Employees may ask for a travel advance of up to 80 percent of the approved budget. The advance is settled against the claim, and any difference is paid or returned within 14 days.")
    p.t(56, y, "5.4 Lost receipts", 14, True); y -= 22
    y = para(p, y, "Describe the cost and sign the lost receipt declaration. Three declarations in a year need the line manager's approval.")
    p = ps[5]; header(p, "6. Exceptions and review", 6, T); y = 730
    p.t(56, y, "6.1 Exceptions", 14, True); y -= 22
    y = para(p, y, "Exceptions to this policy need written approval from the Head of Finance and are recorded in the exceptions register. Repeated exceptions for the same reason will trigger a review of the rule.")
    p.t(56, y, "6.2 Compliance", 14, True); y -= 22
    y = para(p, y, "Finance reviews a sample of claims each quarter. Claims that break the policy may be refused, and serious or repeated breaches are handled under the disciplinary procedure.")
    p.t(56, y, "6.3 Review", 14, True); y -= 22
    y = para(p, y, "This policy is reviewed every year by Finance with Human Resources. Version 3.2 replaces version 3.1 and takes effect on the first working day of the new financial year.")
    p.t(56, y - 10, "Questions: finance@northwind.example.com", 11)
    return ps

def letter():
    p = Page(); p.rect(0, 800, 595, 42, "0.145 0.388 0.922"); p.ops.append("1 g"); p.t(56, 815, "Northwind Holdings", 13, True); p.ops.append("0 g")
    p.t(56, 740, "14 Harbour Street, Riverton", 10); p.t(56, 726, "operations@northwind.example.com", 10)
    p.t(400, 740, "Ref: NWH/OPS/2026/118", 10); p.t(400, 726, "18 December 2026", 10)
    p.t(56, 680, "Mr. Tendai Marlow", 11); p.t(56, 665, "Director, Bluewater Facilities Ltd", 11); p.t(56, 650, "7 Quay Road, Riverton", 11)
    p.t(56, 610, "Subject: Renewal of the facilities services agreement", 13, True)
    y = 580
    y = para(p, y, "Dear Mr. Marlow,", n=90)
    y = para(p, y, "Thank you for the service your team has given our offices over the past two years. We would like to renew the facilities services agreement for a further twelve months from 1 February 2027 on the existing scope.", n=90)
    y = para(p, y, "We propose to keep the monthly fee at its current level and to add a quarterly review meeting, so that response times and open requests can be discussed together. We ask that the revised schedule of services is sent to us by 15 January 2027 for approval.", n=90)
    y = para(p, y, "Please confirm in writing that you accept these terms. Our Procurement team, led by Ms. Zainab Kimani, will prepare the agreement for signature once we receive your confirmation.", n=90)
    y = para(p, y, "Yours sincerely,", n=90)
    p.t(56, y - 30, "Amara Okello", 12, True); p.t(56, y - 46, "Operations Manager, Northwind Holdings", 10)
    p.t(56, 40, "Invented sample letter for the EDMS+ demo.", 9)
    return [p]

# ---------------------------------------------------------------- PNG
def png(w, h, pixel):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w): raw += bytes(pixel(x, y))
    def chunk(t, d): c = struct.pack(">I", len(d)) + t + d; return c + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")

def site(x, y):
    W, H = 600, 400
    if y < 270:
        t = y / 270; c = (int(120 + 100 * t), int(170 + 60 * t), int(235 - 20 * t))
    else: c = (86, 140, 96)
    if (x - 470) ** 2 + (y - 70) ** 2 < 38 ** 2: c = (255, 224, 120)
    for bx, bw, bh, col in [(60, 90, 150, (70, 84, 110)), (160, 70, 210, (92, 108, 138)), (240, 110, 120, (60, 72, 98)), (360, 80, 175, (84, 98, 128))]:
        if bx <= x < bx + bw and 270 - bh <= y < 270:
            c = col
            if (x - bx) % 18 in range(6, 12) and (y - (270 - bh)) % 22 in range(6, 14): c = (250, 232, 150)
    if y > 330 and abs(x - 300) < (y - 300) * 0.6: c = (128, 128, 134)
    return c

def chart(x, y):
    c = (246, 248, 253)
    if 40 <= x < 440 and y == 420 or x == 40 and 40 <= y <= 420: c = (90, 100, 120)
    for i, hgt in enumerate([120, 200, 160, 280, 240]):
        bx = 60 + i * 75
        if bx <= x < bx + 55 and 420 - hgt <= y < 420: c = [(37, 99, 235), (91, 141, 239), (16, 185, 129), (245, 158, 11), (139, 92, 246)][i]
    if y % 70 == 0 and 40 < x < 440 and 40 < y < 420 and c == (246, 248, 253): c = (226, 232, 240)
    return c

TEXT = """Facilities walk-round notes, Riverton office

Date: 16 December 2026
Present: Amara Okello, Zainab Kimani, Joseph Bett

1. Reception: the left lift needs a new button panel. Engineer booked for 6 January.
2. Second floor: three desks without power sockets; request raised with Bluewater Facilities.
3. Kitchen: dishwasher replaced and under warranty until December 2028.
4. Car park: lighting at the north gate is out. Ask the landlord to repair before the end of the month.

Next walk-round: 20 January 2027.
"""

def b64chunks(b, n=6000):
    s = base64.b64encode(b).decode()
    return [s[i:i + n] for i in range(0, len(s), n)]

def kt_list(name, chunks):
    body = ",\n".join(f'        "{c}"' for c in chunks)
    return f"    private val {name} = listOf(\n{body},\n    )\n"

def main():
    pol, let = policy(), letter()
    files = {"letterPdf": build_pdf(let), "policyPdf": build_pdf(pol), "sitePng": png(600, 400, site), "chartPng": png(480, 480, chart)}
    for k, v in files.items(): assert len(v) < 200_000, (k, len(v))
    parts = ["package com.edmsplus.mobile.core.datafake\n\nimport kotlin.io.encoding.Base64\nimport kotlin.io.encoding.ExperimentalEncodingApi\n\n"
             "/** GENERATED by tools/generate_samples.py. Invented sample content, embedded so it works on every target. */\n"
             "@OptIn(ExperimentalEncodingApi::class)\ninternal object SampleAssets {\n"]
    for k, v in files.items(): parts.append(kt_list(k + "Base64", b64chunks(v)) + "\n")
    for k in files: parts.append(f"    val {k}: ByteArray by lazy {{ Base64.decode({k}Base64.joinToString(\"\")) }}\n")
    tx = TEXT.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$").split("\n")
    parts.append("\n    val notesText: String = listOf(\n" + ",\n".join(f'        "{l}"' for l in tx) + ",\n    ).joinToString(\"\\n\")\n")
    def pt(pg): return " ".join(pg.text)
    kt = lambda s: s.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
    parts.append("\n    /** Text of each page of the policy PDF, for text search. */\n    val policyPageText: List<String> = listOf(\n" + ",\n".join(f'        "{kt(pt(p))}"' for p in pol) + ",\n    )\n")
    parts.append("\n    /** Text of the letter PDF. */\n    val letterText: String = \"" + kt(pt(let[0])) + "\"\n}\n")
    open(OUT, "w").write("".join(parts))
    print({k: len(v) for k, v in files.items()})
main()
