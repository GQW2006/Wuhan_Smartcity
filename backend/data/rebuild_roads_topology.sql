-- 重建路网拓扑（2026-12-14）
-- 输入：roads_route（1781 条清洗后的道路线）
-- 思路：ST_SnapToGrid(0.0001) + 端点吸附(0.001) → ST_Node 打断 → 连通分量诊断 → 最小生成树补缝连接边 → pgr_extractVertices 建拓扑
SET client_encoding TO 'UTF8';
SET statement_timeout = '600s';

BEGIN;

-- 0. 备份旧拓扑
DROP TABLE IF EXISTS roads_noded_bak, roads_vertices_bak;
ALTER TABLE roads_noded RENAME TO roads_noded_bak;
ALTER TABLE roads_vertices RENAME TO roads_vertices_bak;
ALTER INDEX IF EXISTS idx_roads_noded_geom RENAME TO idx_roads_noded_geom_bak;
ALTER INDEX IF EXISTS idx_roads_noded_source RENAME TO idx_roads_noded_source_bak;
ALTER INDEX IF EXISTS idx_roads_noded_target RENAME TO idx_roads_noded_target_bak;
ALTER INDEX IF EXISTS idx_roads_vertices_geom RENAME TO idx_roads_vertices_geom_bak;

-- 1. 补缝连接线车速
INSERT INTO road_speed_ref(type, speed_kmh, note)
VALUES ('connector', 20, '拓扑补缝连接线')
ON CONFLICT (type) DO NOTHING;

-- 2. 新建路段表（节点打断后的边，继承原道路名称/等级）
CREATE TABLE roads_noded (
  id bigint PRIMARY KEY,
  geom geometry(LineString,4326),
  name varchar,
  type varchar,
  length_m double precision,
  cost double precision,
  reverse_cost double precision,
  source bigint,
  target bigint
);

INSERT INTO roads_noded (id, geom, name, type, length_m)
SELECT s.id, s.geom, r.name, COALESCE(r.type, 'unclassified'),
       ST_Length(s.geom::geography)
FROM roads_split_tmp s
LEFT JOIN LATERAL (
  SELECT b.name, b.type FROM roads_route b
  ORDER BY b.geom <-> ST_LineInterpolatePoint(s.geom, 0.5)
  LIMIT 1
) r ON true;

UPDATE roads_noded n
SET cost = n.length_m / (ref.speed_kmh / 3.6),
    reverse_cost = n.length_m / (ref.speed_kmh / 3.6)
FROM road_speed_ref ref
WHERE ref.type = n.type;

UPDATE roads_noded
SET cost = length_m / (20 / 3.6),
    reverse_cost = length_m / (20 / 3.6)
WHERE cost IS NULL;

-- 3. 追加最小生成树补缝连接边（连接 435 个连通分量 → 1 个）
\i 'D:/KuGou/gqw/Wuhan_Smartcity/backend/data/_insert_connectors.sql'

INSERT INTO roads_noded (id, geom, name, type, length_m)
SELECT (SELECT max(id) FROM roads_noded) + row_number() OVER (ORDER BY c.a, c.b),
       ST_SetSRID(ST_MakeLine(va.geom, vb.geom), 4326),
       '拓扑连接线',
       'connector',
       ST_Length(ST_MakeLine(va.geom, vb.geom)::geography)
FROM vconn_tmp c
JOIN roads_vertices_tmp va ON va.id = c.a
JOIN roads_vertices_tmp vb ON vb.id = c.b;

UPDATE roads_noded n
SET cost = n.length_m / (ref.speed_kmh / 3.6),
    reverse_cost = n.length_m / (ref.speed_kmh / 3.6)
FROM road_speed_ref ref
WHERE ref.type = 'connector' AND n.type = 'connector';

-- 3.5 坐标归一化到 1e-6° 网格，合并浮点级重复顶点，清理纳米级零长边
UPDATE roads_noded SET geom = ST_SnapToGrid(geom, 0.000001);
DELETE FROM roads_noded WHERE ST_Length(geom) <= 0;
UPDATE roads_noded SET length_m = ST_Length(geom::geography);
UPDATE roads_noded n
SET cost = n.length_m / (ref.speed_kmh / 3.6),
    reverse_cost = n.length_m / (ref.speed_kmh / 3.6)
FROM road_speed_ref ref
WHERE ref.type = n.type;
UPDATE roads_noded
SET cost = length_m / (20 / 3.6),
    reverse_cost = length_m / (20 / 3.6)
WHERE cost IS NULL;

-- 4. 用 pgr_extractVertices 重新提取顶点并回填 source/target
CREATE TABLE roads_vertices AS
SELECT * FROM pgr_extractVertices('SELECT id, geom FROM roads_noded');

UPDATE roads_noded s
SET source = v.id
FROM roads_vertices v, unnest(v.out_edges) e
WHERE e = s.id;

UPDATE roads_noded s
SET target = v.id
FROM roads_vertices v, unnest(v.in_edges) e
WHERE e = s.id;

-- 5. 主键与索引
ALTER TABLE roads_vertices ADD PRIMARY KEY (id);
CREATE INDEX idx_roads_noded_geom ON roads_noded USING gist(geom);
CREATE INDEX idx_roads_noded_source ON roads_noded(source);
CREATE INDEX idx_roads_noded_target ON roads_noded(target);
CREATE INDEX idx_roads_vertices_geom ON roads_vertices USING gist(geom);

-- 清理临时表
DROP TABLE IF EXISTS vconn_tmp;
DROP TABLE IF EXISTS vcomp_tmp;

COMMIT;
