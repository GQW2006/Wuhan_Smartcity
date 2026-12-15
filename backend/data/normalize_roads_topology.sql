SET client_encoding TO 'UTF8';
SET statement_timeout = '300s';
BEGIN;
-- 将坐标归一化到 1e-6°（约0.1米）网格，合并 ST_Node 产生的浮点级重复顶点
UPDATE roads_noded SET geom = ST_SnapToGrid(geom, 0.000001);
DELETE FROM roads_noded WHERE ST_Length(geom) <= 0;

-- 重算长度与成本
UPDATE roads_noded SET length_m = ST_Length(geom::geography);
UPDATE roads_noded n
SET cost = n.length_m / (ref.speed_kmh / 3.6),
    reverse_cost = n.length_m / (ref.speed_kmh / 3.6)
FROM road_speed_ref ref
WHERE ref.type = n.type;
UPDATE roads_noded SET cost = length_m / (20/3.6), reverse_cost = length_m / (20/3.6) WHERE cost IS NULL;

-- 从约束/索引重建顶点
ALTER TABLE roads_noded DROP CONSTRAINT IF EXISTS roads_noded_source_fkey;
ALTER TABLE roads_noded DROP CONSTRAINT IF EXISTS roads_noded_target_fkey;
DROP TABLE IF EXISTS roads_vertices;
CREATE TABLE roads_vertices AS
SELECT * FROM pgr_extractVertices('SELECT id, geom FROM roads_noded');

UPDATE roads_noded s SET source = v.id
FROM roads_vertices v, unnest(v.out_edges) e WHERE e = s.id;
UPDATE roads_noded s SET target = v.id
FROM roads_vertices v, unnest(v.in_edges) e WHERE e = s.id;

ALTER TABLE roads_vertices ADD PRIMARY KEY (id);
ALTER TABLE roads_noded ADD CONSTRAINT roads_noded_source_fkey FOREIGN KEY (source) REFERENCES roads_vertices(id);
ALTER TABLE roads_noded ADD CONSTRAINT roads_noded_target_fkey FOREIGN KEY (target) REFERENCES roads_vertices(id);
CREATE INDEX idx_roads_vertices_geom ON roads_vertices USING gist(geom);
COMMIT;
