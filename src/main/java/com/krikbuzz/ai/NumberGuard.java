package com.krikbuzz.ai;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rejects AI text containing any number that isn't in the source data: the main defence against made-up stats. */
public final class NumberGuard {

	private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");

	private NumberGuard() {
	}

	public static Set<String> numbersIn(String text) {
		Set<String> out = new HashSet<>();
		if (text == null) {
			return out;
		}
		Matcher m = NUMBER.matcher(text);
		while (m.find()) {
			out.add(normalise(m.group()));
		}
		return out;
	}

	/** True if every number in the text also appears among the allowed numbers. */
	public static boolean allowed(String text, Set<String> allowedNumbers) {
		Set<String> allowed = new HashSet<>();
		allowedNumbers.forEach((n) -> allowed.add(normalise(n)));
		return allowed.containsAll(numbersIn(text));
	}

	/** "07" and "7" are the same number; "7.50" and "7.5" too. */
	private static String normalise(String n) {
		String s = n.contains(".") ? n.replaceAll("0+$", "").replaceAll("\\.$", "") : n;
		s = s.replaceFirst("^0+(?=\\d)", "");
		return s;
	}

}
