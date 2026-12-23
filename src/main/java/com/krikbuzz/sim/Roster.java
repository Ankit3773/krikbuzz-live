package com.krikbuzz.sim;

import java.util.List;

/** Two fixed, fictional teams of 11. Batting order = list order; the last 5 players of each side bowl. */
public final class Roster {

	public static final List<String> MUMBAI_MAVERICKS = List.of("A. Deshmane", "R. Kotwal", "S. Pradhan",
			"V. Malvankar", "N. Thakre", "P. Salvi", "D. Ghatge", "K. Bhosle", "M. Raut", "T. Wagle", "Y. Chitnis");

	public static final List<String> DELHI_DYNAMOS = List.of("H. Saxena", "J. Ahuja", "L. Bhatia", "G. Khanna",
			"O. Sethi", "B. Malhotra", "C. Duggal", "E. Narang", "F. Tandon", "I. Grover", "U. Bakshi");

	private Roster() {
	}

	/** Innings 1: Mumbai bat. Innings 2: Delhi bat. */
	public static List<String> battingTeam(int innings) {
		return innings == 1 ? MUMBAI_MAVERICKS : DELHI_DYNAMOS;
	}

	public static List<String> bowlers(int innings) {
		List<String> fielding = innings == 1 ? DELHI_DYNAMOS : MUMBAI_MAVERICKS;
		return fielding.subList(fielding.size() - 5, fielding.size());
	}

	/** Name at a batting position; past the 11th (only after all out) it is shown as "-". */
	public static String batter(int innings, int position) {
		List<String> team = battingTeam(innings);
		return position < team.size() ? team.get(position) : "-";
	}

}
