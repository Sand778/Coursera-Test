"""Busca `if a: if b: x` seguido de elif/else en la linea siguiente: GDScript lo asocia al if interior y la rama se pierde sin avisar."""
import glob, re, sys
bad = 0
for f in glob.glob('src/**/*.gd', recursive=True) + glob.glob('tests/*.gd'):
    L = open(f).read().split('\n')
    for i in range(len(L) - 1):
        a, b = L[i], L[i + 1]
        if len(a) - len(a.lstrip('\t')) != len(b) - len(b.lstrip('\t')) or not re.match(r'(elif |else:)', b.strip()): continue
        q = re.sub(r'"(\\\\.|[^"\\\\])*"', '""', a.strip())
        if re.match(r'(if|elif|for|while) ', q) and re.search(r'[:;]\s*(if|for|while) .*:', q[3:]): bad += 1; print('ERROR rama ambigua %s:%d' % (f, i + 1))
sys.exit(bad > 0)
