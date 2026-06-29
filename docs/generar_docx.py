#!/usr/bin/env python3
"""Convierte docs/documentacion-configuracion.md en un archivo .docx con formato.

Uso:
    python3 docs/generar_docx.py

No requiere pandoc; usa python-docx. Maneja: front-matter YAML, titulos (#..),
parrafos, listas (- y numeradas), checkboxes (- [ ]), tablas markdown,
bloques de codigo (```) y los recuadros [ CAPTURA: ... ].
"""
import os
import re

from docx import Document
from docx.shared import Pt, RGBColor, Inches
from docx.enum.text import WD_ALIGN_PARAGRAPH

BASE = os.path.dirname(os.path.abspath(__file__))
MD_PATH = os.path.join(BASE, "documentacion-configuracion.md")
DOCX_PATH = os.path.join(BASE, "documentacion-configuracion.docx")


def parse_front_matter(lines):
    meta = {}
    if lines and lines[0].strip() == "---":
        i = 1
        while i < len(lines) and lines[i].strip() != "---":
            m = re.match(r'(\w+):\s*"?(.*?)"?\s*$', lines[i])
            if m:
                meta[m.group(1)] = m.group(2)
            i += 1
        return meta, lines[i + 1:]
    return meta, lines


def add_code_block(doc, code_lines):
    p = doc.add_paragraph()
    run = p.add_run("\n".join(code_lines))
    run.font.name = "Consolas"
    run.font.size = Pt(9)
    run.font.color.rgb = RGBColor(0x1F, 0x1F, 0x1F)
    p.paragraph_format.left_indent = Inches(0.2)
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(8)


def add_table(doc, rows):
    cols = len(rows[0])
    table = doc.add_table(rows=0, cols=cols)
    table.style = "Light Grid Accent 1"
    for r_idx, row in enumerate(rows):
        cells = table.add_row().cells
        for c_idx, cell_text in enumerate(row):
            cells[c_idx].text = cell_text
            if r_idx == 0:
                for par in cells[c_idx].paragraphs:
                    for run in par.runs:
                        run.bold = True


def add_capture(doc, text):
    p = doc.add_paragraph()
    run = p.add_run("📷 " + text)
    run.italic = True
    run.font.color.rgb = RGBColor(0x80, 0x80, 0x80)
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(4)


def inline_clean(text):
    # quita marcas de negrita/codigo inline simples
    text = re.sub(r"\*\*(.+?)\*\*", r"\1", text)
    text = re.sub(r"`(.+?)`", r"\1", text)
    text = re.sub(r"\[(.+?)\]\((.+?)\)", r"\1 (\2)", text)
    return text


def main():
    with open(MD_PATH, encoding="utf-8") as f:
        lines = f.read().split("\n")

    meta, lines = parse_front_matter(lines)

    doc = Document()

    if meta.get("title"):
        doc.add_heading(meta["title"], level=0)
    if meta.get("subtitle"):
        p = doc.add_paragraph(meta["subtitle"])
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        for run in p.runs:
            run.italic = True
    if meta.get("author"):
        doc.add_paragraph(meta["author"])
    if meta.get("date"):
        doc.add_paragraph(meta["date"])
    doc.add_paragraph("")

    i = 0
    n = len(lines)
    while i < n:
        line = lines[i]

        # Bloque de codigo
        if line.strip().startswith("```"):
            code = []
            i += 1
            while i < n and not lines[i].strip().startswith("```"):
                code.append(lines[i])
                i += 1
            add_code_block(doc, code)
            i += 1
            continue

        # Tabla markdown
        if line.strip().startswith("|") and i + 1 < n and re.match(r"^\s*\|[\s:|-]+\|\s*$", lines[i + 1]):
            rows = []
            header = [c.strip() for c in line.strip().strip("|").split("|")]
            rows.append(header)
            i += 2  # salta separador
            while i < n and lines[i].strip().startswith("|"):
                cells = [inline_clean(c.strip()) for c in lines[i].strip().strip("|").split("|")]
                rows.append(cells)
                i += 1
            add_table(doc, rows)
            continue

        # Captura
        if line.strip().startswith("`[ CAPTURA") or line.strip().startswith("[ CAPTURA"):
            txt = line.strip().strip("`").strip("[]").strip()
            add_capture(doc, txt)
            i += 1
            continue

        # Titulos
        m = re.match(r"^(#{1,6})\s+(.*)$", line)
        if m:
            level = min(len(m.group(1)), 4)
            doc.add_heading(inline_clean(m.group(2)), level=level)
            i += 1
            continue

        # Separador horizontal
        if line.strip() == "---":
            i += 1
            continue

        # Checkbox
        cb = re.match(r"^\s*-\s+\[( |x)\]\s+(.*)$", line)
        if cb:
            mark = "☑ " if cb.group(1) == "x" else "☐ "
            doc.add_paragraph(mark + inline_clean(cb.group(2)), style="List Bullet")
            i += 1
            continue

        # Lista con viñetas
        if re.match(r"^\s*[-*]\s+", line):
            doc.add_paragraph(inline_clean(re.sub(r"^\s*[-*]\s+", "", line)), style="List Bullet")
            i += 1
            continue

        # Lista numerada
        if re.match(r"^\s*\d+\.\s+", line):
            doc.add_paragraph(inline_clean(re.sub(r"^\s*\d+\.\s+", "", line)), style="List Number")
            i += 1
            continue

        # Cita
        if line.strip().startswith(">"):
            p = doc.add_paragraph(inline_clean(line.strip().lstrip(">").strip()))
            for run in p.runs:
                run.italic = True
            i += 1
            continue

        # Parrafo normal / vacio
        if line.strip():
            doc.add_paragraph(inline_clean(line.strip()))
        i += 1

    doc.save(DOCX_PATH)
    print("Generado:", DOCX_PATH)


if __name__ == "__main__":
    main()
