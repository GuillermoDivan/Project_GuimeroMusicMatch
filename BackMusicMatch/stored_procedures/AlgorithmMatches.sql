DELIMITER $$

CREATE PROCEDURE generateAlgorithm(loggedUserId bigint)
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
  AND COALESCE((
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
      WHERE existing_match.active = true
        AND (
             (existing_match.user_id_1 = loggedUserId AND existing_match.user_id_2 = candidate.user_id)
          OR (existing_match.user_id_1 = candidate.user_id AND existing_match.user_id_2 = loggedUserId)
        )
  );
END$$

DELIMITER ;
