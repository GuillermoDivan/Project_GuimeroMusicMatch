-- Disposable MySQL schema for the real generateAlgorithm procedure.
-- Deliberately permits repeated artist rows to verify set, not rank/list semantics.
CREATE DATABASE jaccard_qa;
USE jaccard_qa;
CREATE TABLE users (user_id BIGINT PRIMARY KEY, active BOOLEAN, birthdate DATE, gender VARCHAR(20), role VARCHAR(20) DEFAULT 'USER');
CREATE TABLE users_artists (user_user_id BIGINT, artists_artist_id VARCHAR(40));
CREATE TABLE match_preferences (
  user_id BIGINT PRIMARY KEY, active BOOLEAN, min_age INT, max_age INT,
  male BOOLEAN, female BOOLEAN, other BOOLEAN,
  long_term_relationship BOOLEAN, just_friends BOOLEAN, right_now BOOLEAN,
  compatibility_percentage VARCHAR(40), distance VARCHAR(40)
);
CREATE TABLE matches (user_id_1 BIGINT, user_id_2 BIGINT);
CREATE TABLE user_locations (user_id BIGINT PRIMARY KEY, latitude DECIMAL(7,4), longitude DECIMAL(7,4), received_at DATETIME(6), expires_at DATETIME(6));
INSERT INTO users(user_id,active,birthdate,gender) VALUES (1,true,'2000-01-01','OTRX'),(2,true,'2000-01-01','OTRX');
INSERT INTO match_preferences VALUES
  (1,true,18,99,true,true,true,true,true,true,'NO_DESAFINAN','MUY_LEJOS'),
  (2,true,18,99,true,true,true,true,true,true,'NO_DESAFINAN','MUY_LEJOS');
-- Puntos ficticios, explícitos y consentidos únicamente para fixtures de prueba.
SET @received=UTC_TIMESTAMP(6);
INSERT INTO user_locations VALUES (1,0,0,@received,DATE_ADD(@received,INTERVAL 720 HOUR)),
 (2,0,0,@received,DATE_ADD(@received,INTERVAL 720 HOUR));
INSERT INTO users_artists VALUES (1,'a'),(1,'a'),(1,'b'),(2,'b'),(2,'c'),(2,'a');
