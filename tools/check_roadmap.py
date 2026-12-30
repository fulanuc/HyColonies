#!/usr/bin/env python3
"""Confere se as 107 funcionalidades aparecem uma única vez no ROADMAP.md."""
import re
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ROADMAP = ROOT / "docs" / "ROADMAP.md"
DEFAULT_MAP = Path("/workspace/hytale-deep-study/MINECOLONIES_FEATURE_MAP.md")
VERSIONS = ["0.1.x", "0.2", "0.3", "0.4", "0.5", "0.6", "0.7", "0.8", "0.9", "1.0"]


def cells(line):
    return [c.strip().replace("**", "") for c in line.strip().strip("|").split("|")]


def section(lines, start, stop_prefix="## "):
    out = []
    active = False
    for line in lines:
        if line.startswith(stop_prefix):
            if active:
                break
            active = line.startswith(start)
            continue
        if active:
            out.append(line)
    return out


def main():
    errors = []
    text = ROADMAP.read_text(encoding="utf-8")
    entries = []
    blocks = re.findall(r"<!-- roadmap:([^ ]+) -->(.*?)<!-- /roadmap -->", text, re.S)
    if [v for v, _ in blocks] != VERSIONS:
        errors.append("Seções do roadmap ausentes, duplicadas ou fora de ordem.")
    for version, body in blocks:
        for line in body.splitlines():
            parts = line.strip().split("|")
            if line.startswith("|") and len(parts) > 2 and parts[1].strip().isdigit():
                c = cells(line)
                entries.append((int(c[0]), c[1], c[2], c[3], version))
                if c[3] not in ("Portar", "Adaptar", "Substituir"):
                    errors.append(f"Decisão inválida: {c[1]} -> {c[3]}")
    if len(entries) != 107:
        errors.append(f"Roadmap tem {len(entries)} linhas; esperado: 107.")
    for label, values in (("número", [e[0] for e in entries]), ("nome", [e[1] for e in entries])):
        for value, n in Counter(values).items():
            if n > 1:
                errors.append(f"Funcionalidade duplicada ({label}): {value}")
    missing_ids = set(range(1, 108)) - {e[0] for e in entries}
    if missing_ids:
        errors.append(f"Números ausentes: {sorted(missing_ids)}")

    roadmap = {e[1]: e for e in entries}
    counts = Counter(e[4] for e in entries)
    map_path = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_MAP
    if map_path.exists():
        lines = map_path.read_text(encoding="utf-8").splitlines()
        main_rows = []
        for line in section(lines, "## Tabela Completa"):
            c = cells(line) if line.startswith("|") else []
            if c and c[0] != "Categoria" and not c[0].startswith("---"):
                main_rows.append(c)
        if len(main_rows) != 107:
            errors.append(f"Mapa tem {len(main_rows)} linhas; esperado: 107.")
        names = Counter(c[1] for c in main_rows)
        errors += [f"Duplicada no mapa: {n}" for n, k in names.items() if k > 1]
        errors += [f"Ausente no roadmap: {n}" for n in names if n not in roadmap]
        errors += [f"Ausente no mapa: {n}" for n in roadmap if n not in names]
        for i, c in enumerate(main_rows, 1):
            e = roadmap.get(c[1])
            if not e:
                continue
            target = c[-1].split(" ")[0]
            if (e[0], e[2], e[4]) != (i, c[3], target):
                errors.append(f"Divergência entre roadmap e mapa: {c[1]} ({e}; mapa: {i}, {c[3]}, {target})")

        planned = Counter()
        for line in section(lines, "## Roadmap por versão"):
            c = cells(line) if line.startswith("|") else []
            if len(c) == 7 and c[0] != "Item" and not c[0].startswith("---"):
                planned[c[0]] += 1
                e = roadmap.get(c[0])
                if not e or (e[4], e[2], e[3]) != (c[-1], c[1], c[2]):
                    errors.append(f"Fase do mapa diverge do roadmap: {c[0]}")
        expected = {e[1] for e in entries if e[4] != "0.1.x"}
        errors += [f"Ausente nas fases do mapa: {n}" for n in sorted(expected - set(planned))]
        errors += [f"Duplicada ou indevida nas fases do mapa: {n}" for n, k in planned.items()
                   if k > 1 or n not in expected]
    elif len(sys.argv) > 1:
        errors.append(f"Mapa não encontrado: {map_path}")
    else:
        print("Mapa externo não encontrado; verificado somente o ROADMAP.md.")

    if errors:
        print(chr(10).join("ERRO: " + e for e in errors))
        return 1
    print("OK: 107 funcionalidades, sem ausências e sem duplicatas.")
    for v in VERSIONS:
        print(f"  {v}: {counts[v]}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
