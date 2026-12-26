CREATE TABLE IF NOT EXISTS balls(
 match_id VARCHAR(40), seq BIGINT, game INT, innings INT, over_no INT, ball_no INT,
 batter VARCHAR(40), bowler VARCHAR(40), runs INT, extra VARCHAR(10), wicket BOOLEAN,
 PRIMARY KEY(match_id, seq));
