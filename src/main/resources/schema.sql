CREATE TABLE IF NOT EXISTS balls(
 match_id VARCHAR(40), seq BIGINT, game INT, innings INT, over_no INT, ball_no INT,
 batter VARCHAR(40), bowler VARCHAR(40), runs INT, extra VARCHAR(10), wicket BOOLEAN,
 PRIMARY KEY(match_id, seq));
CREATE TABLE IF NOT EXISTS users(
 id VARCHAR(36) PRIMARY KEY, email VARCHAR(200) UNIQUE, name VARCHAR(80),
 role VARCHAR(10), pass_hash VARCHAR(200));
CREATE TABLE IF NOT EXISTS sessions(token VARCHAR(64) PRIMARY KEY, user_id VARCHAR(36), expires BIGINT);
CREATE TABLE IF NOT EXISTS predictions(
 match_id VARCHAR(40), game INT, innings INT, over_no INT, user_id VARCHAR(36), bucket INT,
 PRIMARY KEY(match_id, game, innings, over_no, user_id));
CREATE TABLE IF NOT EXISTS chat(match_id VARCHAR(40), at_ms BIGINT, name VARCHAR(80), body VARCHAR(300));
CREATE TABLE IF NOT EXISTS commentary(match_id VARCHAR(40), seq BIGINT, body VARCHAR(300), PRIMARY KEY(match_id, seq));
