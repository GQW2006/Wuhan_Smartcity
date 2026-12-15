SET client_encoding TO 'UTF8';
SET statement_timeout = '300s';
BEGIN;
-- 清理 ST_Node 浮点误差产生的纳米级零长边
DELETE FROM roads_noded WHERE length_m IS NULL OR length_m <= 0;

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
