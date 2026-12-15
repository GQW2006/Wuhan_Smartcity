import csv, math, json

rows = []
with open(r"D:/KuGou/gqw/Wuhan_Smartcity/backend/data/_vcomp.csv", newline="", encoding="utf-8") as f:
    for r in csv.DictReader(f):
        rows.append((int(r["id"]), float(r["x"]), float(r["y"]), int(r["component"])))

n = len(rows)
coslat = math.cos(math.radians(30.55))
MX = 111320.0 * coslat
MY = 110540.0

# best[(ca,cb)] = (dist_m, ida, idb)
best = {}
for i in range(n):
    idi, xi, yi, ci = rows[i]
    for j in range(i + 1, n):
        idj, xj, yj, cj = rows[j]
        if ci == cj:
            continue
        dx = (xi - xj) * MX
        dy = (yi - yj) * MY
        d2 = dx * dx + dy * dy
        key = (ci, cj) if ci < cj else (cj, ci)
        cur = best.get(key)
        if cur is None or d2 < cur[0]:
            best[key] = (d2, idi, idj)

edges = [(math.sqrt(v[0]), v[1], v[2], k[0], k[1]) for k, v in best.items()]
edges.sort()

# Kruskal over components
parent = {}
def find(a):
    while parent.get(a, a) != a:
        parent[a] = parent.get(parent[a], parent[a])
        a = parent[a]
    return a
def union(a, b):
    ra, rb = find(a), find(b)
    if ra == rb:
        return False
    parent[rb] = ra
    return True

comps = sorted({r[3] for r in rows})
chosen = []
for d, ida, idb, ca, cb in edges:
    if union(ca, cb):
        chosen.append((d, ida, idb))

# verify one component
roots = {find(c) for c in comps}
print("components:", len(comps), "connectors chosen:", len(chosen), "final roots:", len(roots))
ds = sorted(c[0] for c in chosen)
for k in (10, 50, 100, 250, 500, 1000, 2000, 5000):
    print(f"<= {k}m:", sum(1 for d in ds if d <= k))
print("median(m):", round(ds[len(ds)//2], 1), "p90:", round(ds[int(len(ds)*0.9)], 1), "max:", round(ds[-1], 1))
print("total added km:", round(sum(ds)/1000, 2))

with open(r"D:/KuGou/gqw/Wuhan_Smartcity/backend/data/_connectors.json", "w", encoding="utf-8") as f:
    json.dump([{"dist": round(d, 2), "a": ida, "b": idb} for d, ida, idb in chosen], f)
