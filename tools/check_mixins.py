#!/usr/bin/env python3
"""Confere os alvos dos mixins contra os jars reais, usando javap.

Uso: ./gradlew writeClasspath && python3 tools/check_mixins.py
Um alvo errado normalmente compila, mas derruba o jogo ao abrir.
Gera build/mixin-report.txt com os problemas e as assinaturas das classes alvo.
"""
import os, re, subprocess, sys
from pathlib import Path

ROOT = Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
CLASSPATH = (ROOT / "build/classpath.txt").read_text().strip()
PRIMITIVES = dict(B="byte", C="char", D="double", F="float", I="int", J="long", S="short", Z="boolean", V="void")
cache = {}


def javap(cls):
    if cls not in cache:
        run = subprocess.run(["javap", "-p", "-s", "-c", "-classpath", CLASSPATH, cls], capture_output=True, text=True)
        cache[cls] = parse(cls, run.stdout) if run.returncode == 0 else None
    return cache[cls]


def parse(cls, text):
    members, current = [], None
    for line in text.splitlines():
        if re.match(r"^  \S.*;$", line):
            decl = line.strip().rstrip(";")
            if "(" in decl:
                name = decl.split("(")[0].split()[-1]
                if name.replace("$", ".") == cls.replace("$", "."):
                    name = "<init>"
            else:
                name = decl.split()[-1]
            current = {"name": name, "decl": decl, "desc": "", "code": []}
            members.append(current)
        elif current and line.strip().startswith("descriptor:"):
            current["desc"] = line.split(":", 1)[1].strip()
        elif current and line.startswith("    "):
            current["code"].append(line)
    return members


def param_names(desc):
    """(ILa/b/C$D;[F)V -> ['int', 'D', 'float[]']"""
    out = []
    for arr, kind, obj in re.findall(r"(\[*)([BCDFIJSZ]|L([^;]+);)", desc[1:desc.index(")")]):
        name = re.split(r"[/$]", obj)[-1] if obj else PRIMITIVES[kind]
        out.append(name + "[]" * len(arr))
    return out


def strip_comments(src):
    return re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/', lambda m: m.group(1) or "", src, flags=re.S)


def balanced(src, start):
    """Texto entre o parentese em src[start] e o seu par."""
    depth, quoted = 0, False
    for i in range(start, len(src)):
        c = src[i]
        if c == '"' and src[i - 1] != "\\":
            quoted = not quoted
        elif not quoted and c == "(":
            depth += 1
        elif not quoted and c == ")":
            depth -= 1
            if depth == 0:
                return src[start + 1:i], i + 1
    return "", len(src)


def split_params(text):
    parts, depth, cur = [], 0, ""
    for c in text:
        depth += c in "<(" 
        depth -= c in ">)"
        if c == "," and depth == 0:
            parts.append(cur)
            cur = ""
        else:
            cur += c
    parts.append(cur)
    return [p.strip() for p in parts if p.strip()]


def simple_type(param):
    param = re.sub(r"@[\w.]+(\([^)]*\))?", "", param)
    while "<" in param:
        param = re.sub(r"<[^<>]*>", "", param)
    words = [w for w in param.split() if w != "final"]
    return words[0].split(".")[-1]


def resolve(name, imports, package):
    head, *inner = name.split(".")
    full = imports.get(head, f"{package}.{head}")
    return "$".join([full, *inner])


def check(path, problems, targets_seen):
    src = strip_comments(path.read_text())
    package = re.search(r"package ([\w.]+);", src).group(1)
    imports = {i.split(".")[-1]: i for i in re.findall(r"^import (?:static )?([\w.]+);", src, re.M)}
    header = re.search(r"@Mixin\s*\(", src)
    if not header:
        return
    args, _ = balanced(src, header.end() - 1)
    targets = [resolve(n, imports, package) for n in re.findall(r"([\w.]+)\.class", args)]
    targets += re.findall(r'targets\s*=\s*"([^"]+)"', args)

    def report(msg):
        problems.append(f"{path.name}: {msg}")

    for target in targets:
        members = javap(target)
        if members is None:
            report(f"classe alvo nao encontrada: {target}")
            continue
        targets_seen.add(target)
        names = {m["name"] for m in members}

        for m in re.finditer(r"@Shadow\b([^;{=]*)", src):
            decl = re.sub(r"@[\w.]+", "", m.group(1)).strip()
            name = decl.split("(")[0].split()[-1]
            if name not in names:
                report(f"@Shadow '{name}' nao existe em {target}")

        for m in re.finditer(r'@(Accessor|Invoker)\("([^"]+)"\)', src):
            if m.group(2) not in names:
                report(f"@{m.group(1)} '{m.group(2)}' nao existe em {target}")

        injectors = r"@(Inject|Redirect|ModifyArg|ModifyArgs|ModifyVariable|ModifyReturnValue|ModifyExpressionValue|WrapOperation|WrapWithCondition)\s*\("
        for m in re.finditer(injectors, src):
            kind = m.group(1)
            body, end = balanced(src, m.end() - 1)
            method = re.search(r'\bmethod\s*=\s*(\{[^}]*\}|"[^"]*")', body)
            if not method:
                continue
            optional = re.search(r"\brequire\s*=\s*0\b", body)
            matched = []
            for spec in re.findall(r'"([^"]*)"', method.group(1)):
                name, _, desc = spec.partition("(")
                name = name.rstrip("*")
                found = [x for x in members if x["name"] == name and "(" in x["decl"]
                         and (not desc or x["desc"] == "(" + desc)]
                if not found:
                    report(f"{'(opcional) ' if optional else ''}@{kind}: metodo '{spec}' nao existe em {target}")
                matched += found
            if not matched:
                continue

            for at in re.findall(r'\btarget\s*=\s*"([^"]+)"', body):
                callee = re.match(r"L[^;]+;([^(:]+)(\(.*)?", at)
                if not callee:
                    continue
                name, desc = callee.group(1), callee.group(2) or ""
                shown = '"<init>"' if name == "<init>" else name
                pattern = re.escape(shown + ":" + desc)
                code = "\n".join(l for x in matched for l in x["code"])
                if not re.search(r"[ /.]" + pattern, code):
                    report(f"{'(opcional) ' if optional else ''}@{kind}: '{name}{desc}' nao e chamado dentro do alvo em {target}")

            if kind == "Inject":
                start = src.find("(", re.compile(r"\b(?:void)\s+[\w$]+\s*\(").search(src, end).start())
                params = [simple_type(p) for p in split_params(balanced(src, start)[0]) if "@Local" not in p]
                cut = next((i for i, p in enumerate(params) if p.startswith("CallbackInfo")), 0)
                wanted = params[:cut]
                if wanted and not any(param_names(x["desc"]) == wanted for x in matched):
                    have = " | ".join(str(param_names(x["desc"])) for x in matched)
                    report(f"@Inject em {matched[0]['name']}: parametros {wanted} nao batem com {have}")


def main():
    problems, targets = [], set()
    files = sorted(p for p in (ROOT / "src").rglob("*.java") if "mixin" in p.parts)
    for path in files:
        try:
            check(path, problems, targets)
        except Exception as error:  # nao deixar um arquivo esconder os outros
            problems.append(f"{path.name}: o verificador nao conseguiu ler ({error!r})")
    problems = list(dict.fromkeys(problems))
    lines = [f"{len(files)} arquivos de mixin, {len(targets)} classes alvo, {len(problems)} problema(s)", *problems, ""]
    summary = "\n".join(lines)
    for target in sorted(targets):
        lines.append(f"== {target}")
        lines += [f"  {m['decl']}  {m['desc']}" for m in cache[target]]
    out = ROOT / "build/mixin-report.txt"
    out.parent.mkdir(exist_ok=True)
    out.write_text("\n".join(lines))
    print(summary)
    sys.exit(1 if any("(opcional)" not in p for p in problems) else 0)


if __name__ == "__main__":
    main()
