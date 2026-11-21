"""Characterize the four screenshot queries using SQLite fixtures, never the configured application DB.

This checks join/projection behavior only; it is not a MySQL/JPA integration test.
"""
import json
import re
import sqlite3
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
source = (ROOT / "src/main/java/org/example/repository/OfferTemplateVersionCharspecUseRepository.java").read_text(encoding="utf-8")
queries = {}
for body, name in re.findall(r"@Query\(value\s*=\s*(.*?)nativeQuery\s*=\s*true\)\s*List<Object\[\]>\s+(\w+)\(", source, re.S):
    queries[name] = "".join(json.loads(token) for token in re.findall(r'"(?:[^"\\]|\\.)*"', body))
assert len(queries) == 4, "Expected exactly four annotated SQL queries"

db = sqlite3.connect(":memory:")
db.executescript("""
CREATE TABLE action (action_id INTEGER, action_name TEXT, dynamic_reserve_filter_id INTEGER, priority_filter_id INTEGER);
CREATE TABLE action_price_component_map (action_id INTEGER, price_component_id INTEGER);
CREATE TABLE price_component (price_component_id INTEGER, price_component_name TEXT);
CREATE TABLE price_component_block_map (price_component_id INTEGER, block_id INTEGER);
CREATE TABLE block (block_id INTEGER, block_name TEXT, block_filter_id INTEGER);
CREATE TABLE block_rate_table_map (block_id INTEGER, rate_table_id INTEGER);
CREATE TABLE rate_table (rate_table_id INTEGER, rate_table_name TEXT);
CREATE TABLE rate_table_columns (rate_table_id INTEGER, normalizer_id INTEGER);
CREATE TABLE normalizer (normalizer_id INTEGER, normalizer_name TEXT);
CREATE TABLE normalizer_charspec_map (normalizer_id INTEGER, char_spec_id INTEGER, domain_id INTEGER);
CREATE TABLE rating_filter (rating_filter_id INTEGER, rating_filter_name TEXT);
CREATE TABLE rating_filter_rate_table_map (rating_filter_id INTEGER, rate_table_id INTEGER);
INSERT INTO action VALUES (1,'Action with all branches',100,200),(2,'Dynamic without PC',100,NULL),(3,'Block filter without direct block-rate map',NULL,NULL);
INSERT INTO action_price_component_map VALUES (1,10),(3,11);
INSERT INTO price_component VALUES (10,'PC 10'),(11,'PC 11');
INSERT INTO price_component_block_map VALUES (10,20),(11,21);
INSERT INTO block VALUES (20,'Block 20',300),(21,'Block 21',300);
INSERT INTO block_rate_table_map VALUES (20,30);
INSERT INTO rate_table VALUES (30,'Rate A'),(31,'Rate B'),(32,'Rate Dynamic'),(33,'Rate Priority');
INSERT INTO rate_table_columns VALUES (30,40),(31,41),(32,42),(33,43);
INSERT INTO normalizer VALUES (40,'Norm A'),(41,'Norm B'),(42,'Norm Dynamic'),(43,'Norm Priority');
INSERT INTO normalizer_charspec_map VALUES (40,99,1),(41,99,1),(42,99,1),(43,99,1);
INSERT INTO rating_filter VALUES (100,'Dynamic filter'),(200,'Priority filter'),(300,'Block filter');
INSERT INTO rating_filter_rate_table_map VALUES (100,32),(100,32),(200,33),(300,31);
""")
params = {"charSpecId": 99, "charspecId": 99, "domainId": 1}
rows = {name: db.execute(sql, params).fetchall() for name, sql in queries.items()}
expected_widths = {
    "findTreeData": 10,
    "findActionDynamicFilterRateTableNormalizer": 8,
    "findActionPriorityFilterRateTableNormalizer": 8,
    "findActionPriceComponentBlockFilterRateTableNormalizer": 12,
}
for name, width in expected_widths.items():
    assert rows[name] and all(len(row) == width for row in rows[name]), name
    assert not db.execute(queries[name], dict(params, domainId=2)).fetchall(), name
    assert not db.execute(queries[name], dict(params, charSpecId=999, charspecId=999)).fetchall(), name

assert [(row[0], row[2], row[4], row[6], row[8]) for row in rows["findTreeData"]] == [(1, 10, 20, 30, 40)]
dynamic_rows = rows["findActionDynamicFilterRateTableNormalizer"]
assert [(row[0], row[2], row[4], row[6]) for row in dynamic_rows] == [(1, 100, 32, 42), (2, 100, 32, 42)]
priority_rows = rows["findActionPriorityFilterRateTableNormalizer"]
assert [(row[0], row[2], row[4], row[6]) for row in priority_rows] == [(1, 200, 33, 43)]
block_rows = rows["findActionPriceComponentBlockFilterRateTableNormalizer"]
assert [row[0] for row in block_rows] == [1, 3], "A complete filter path must work without a direct Block–Rate map"
assert all(row[8:12] == (31, "Rate B", 41, "Norm B") for row in block_rows)

print(json.dumps({
    "engine": "SQLite in-memory fixture; not MySQL/JPA",
    "queries": {name: {"columns": expected_widths[name], "rows": len(value)} for name, value in rows.items()},
    "block_filter_rate": {"id": block_rows[0][8], "name": block_rows[0][9], "normalizer_id": block_rows[0][10]},
    "complete_block_filter_path_without_direct_block_rate_map_is_included": True,
    "dynamic_path_without_pc_is_included": True,
    "domain_and_characteristic_filters_checked": True,
}, ensure_ascii=False, indent=2))
db.close()
