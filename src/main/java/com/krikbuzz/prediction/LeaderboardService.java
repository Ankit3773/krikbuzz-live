package com.krikbuzz.prediction;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Top 20 fans by total points across all cycles of a match. Ties share a rank (1, 1, 3...). */
@Service
public class LeaderboardService {

	public record Entry(int rank, long userId, String name, long points) {
	}

	private final JdbcTemplate jdbc;

	public LeaderboardService(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<Entry> top20(String matchId) {
		record Row(long userId, String name, long points) {
		}
		List<Row> rows = jdbc.query("""
				SELECT u.id AS user_id, u.name, SUM(p.points) AS points
				FROM predictions p JOIN users u ON u.id = p.user_id
				WHERE p.match_id = ? AND p.points IS NOT NULL
				GROUP BY u.id, u.name
				ORDER BY points DESC, u.name ASC, u.id ASC
				LIMIT 20
				""", (rs, i) -> new Row(rs.getLong("user_id"), rs.getString("name"), rs.getLong("points")), matchId);
		List<Entry> out = new ArrayList<>();
		for (int i = 0; i < rows.size(); i++) {
			Row r = rows.get(i);
			boolean tie = i > 0 && rows.get(i - 1).points() == r.points();
			int rank = tie ? out.get(i - 1).rank() : i + 1;
			out.add(new Entry(rank, r.userId(), r.name(), r.points()));
		}
		return out;
	}

}
