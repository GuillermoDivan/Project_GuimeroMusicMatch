DELIMITER $$

DROP PROCEDURE IF EXISTS generateAlgorithm$$
DROP FUNCTION IF EXISTS geo_eligible$$
DROP FUNCTION IF EXISTS geo_distance_km$$
DROP FUNCTION IF EXISTS geo_radius_km$$

CREATE FUNCTION geo_radius_km(preference VARCHAR(40)) RETURNS INT DETERMINISTIC NO SQL
RETURN CASE preference WHEN 'MUY_CERCA' THEN 5 WHEN 'CERCA' THEN 25
    WHEN 'LEJOS' THEN 100 WHEN 'MUY_LEJOS' THEN 500 ELSE NULL END$$

-- Haversine, radio terrestre medio IUGG6371.0088km; sin redondeo ni tolerancia de negocio.
CREATE FUNCTION geo_distance_km(lat1 DOUBLE, lon1 DOUBLE, lat2 DOUBLE, lon2 DOUBLE)
RETURNS DOUBLE DETERMINISTIC NO SQL
BEGIN
    DECLARE h DOUBLE;
    IF lat1 IS NULL OR lat2 IS NULL OR lon1 IS NULL OR lon2 IS NULL
       OR ABS(lat1)>90 OR ABS(lat2)>90 OR ABS(lon1)>180 OR ABS(lon2)>180 THEN RETURN NULL; END IF;
    SET h = LEAST(1.0, GREATEST(0.0, POW(SIN(RADIANS(lat2-lat1)/2),2)
        + COS(RADIANS(lat1))*COS(RADIANS(lat2))*POW(SIN(RADIANS(lon2-lon1)/2),2)));
    RETURN 2*6371.0088*ASIN(SQRT(h));
END$$

CREATE FUNCTION geo_eligible(first_id BIGINT, second_id BIGINT, at_utc DATETIME(6))
RETURNS BOOLEAN READS SQL DATA
BEGIN
    RETURN EXISTS (
        SELECT 1 FROM users a JOIN users b ON b.user_id=second_id
        JOIN match_preferences pa ON pa.user_id=a.user_id AND pa.active=true
        JOIN match_preferences pb ON pb.user_id=b.user_id AND pb.active=true
        JOIN user_locations la ON la.user_id=a.user_id
        JOIN user_locations lb ON lb.user_id=b.user_id
        WHERE a.user_id=first_id AND a.active=true AND b.active=true
          AND a.role='USER' AND b.role='USER'
          AND la.received_at<=at_utc AND lb.received_at<=at_utc
          AND la.expires_at=DATE_ADD(la.received_at, INTERVAL 720 HOUR)
          AND lb.expires_at=DATE_ADD(lb.received_at, INTERVAL 720 HOUR)
          AND at_utc<la.expires_at AND at_utc<lb.expires_at
          AND geo_distance_km(la.latitude,la.longitude,lb.latitude,lb.longitude)<=geo_radius_km(pa.distance)
          AND geo_distance_km(la.latitude,la.longitude,lb.latitude,lb.longitude)<=geo_radius_km(pb.distance)
    );
END$$

CREATE PROCEDURE generateAlgorithm(loggedUserId bigint)
READS SQL DATA
BEGIN
SELECT loggedUserId AS user1,
       candidate.user_id AS user2,
       COALESCE(
           100.0 * (
               SELECT COUNT(DISTINCT logged_artists.artists_artist_id)
               FROM users_artists logged_artists
               INNER JOIN users_artists candidate_artists
                   ON candidate_artists.artists_artist_id = logged_artists.artists_artist_id
               WHERE logged_artists.user_user_id = loggedUserId
                 AND candidate_artists.user_user_id = candidate.user_id
           ) / NULLIF((
               SELECT COUNT(DISTINCT union_artists.artists_artist_id)
               FROM users_artists union_artists
               WHERE union_artists.user_user_id IN (loggedUserId, candidate.user_id)
           ), 0),
           0
       ) AS compatibility_percentage
FROM users candidate
INNER JOIN match_preferences candidate_preferences
    ON candidate_preferences.user_id = candidate.user_id
   AND candidate_preferences.active = true
INNER JOIN match_preferences logged_preferences
    ON logged_preferences.user_id = loggedUserId
   AND logged_preferences.active = true
WHERE candidate.user_id <> loggedUserId
  AND geo_eligible(loggedUserId, candidate.user_id, UTC_TIMESTAMP(6))
  AND candidate.active = true
  AND candidate.birthdate IS NOT NULL
  AND TIMESTAMPDIFF(YEAR, candidate.birthdate, CURDATE())
      BETWEEN logged_preferences.min_age AND logged_preferences.max_age
  AND (
       (logged_preferences.male AND candidate.gender = 'MASCULINO')
    OR (logged_preferences.female AND candidate.gender = 'FEMENINO')
    OR (logged_preferences.other AND candidate.gender = 'OTRX')
  )
  AND (
       (logged_preferences.long_term_relationship AND candidate_preferences.long_term_relationship)
    OR (logged_preferences.just_friends AND candidate_preferences.just_friends)
    OR (logged_preferences.right_now AND candidate_preferences.right_now)
  )
  AND COALESCE(
      100.0 * (
          SELECT COUNT(DISTINCT logged_artists.artists_artist_id)
          FROM users_artists logged_artists
          INNER JOIN users_artists candidate_artists
              ON candidate_artists.artists_artist_id = logged_artists.artists_artist_id
          WHERE logged_artists.user_user_id = loggedUserId
            AND candidate_artists.user_user_id = candidate.user_id
      ) / NULLIF((
          SELECT COUNT(DISTINCT union_artists.artists_artist_id)
          FROM users_artists union_artists
          WHERE union_artists.user_user_id IN (loggedUserId, candidate.user_id)
      ), 0),
      0
  ) >= CASE logged_preferences.compatibility_percentage
        WHEN 'MELODIAS_GEMELAS' THEN 91
        WHEN 'RITMO_PERFECTO' THEN 81
        WHEN 'BUENOS_ACORDES' THEN 71
        WHEN 'NOTAS_SIMILARES' THEN 55
        WHEN 'NO_DESAFINAN' THEN 40
        ELSE 0
      END
  AND NOT EXISTS (
      SELECT 1
      FROM matches existing_match
       WHERE (
             (existing_match.user_id_1 = loggedUserId AND existing_match.user_id_2 = candidate.user_id)
          OR (existing_match.user_id_1 = candidate.user_id AND existing_match.user_id_2 = loggedUserId)
        )
  );
END$$

DELIMITER ;
