package com.krikbuzz.chat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * First moderation step, no AI: whole-word, case-insensitive matching against moderation/blocklist.txt.
 * Catches simple dodges: repeated letters (fuuuck), digits/symbols for letters (chut1ya, $hit) and * for a letter (f*ck).
 */
@Component
public class Blocklist {

	private final List<String> words = new ArrayList<>();

	private final List<String> phrases = new ArrayList<>();

	public Blocklist() throws IOException {
		this(new ClassPathResource("moderation/blocklist.txt").getInputStream());
	}

	Blocklist(InputStream in) throws IOException {
		try (in) {
			for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
				String entry = line.strip();
				if (entry.isEmpty() || entry.startsWith("#")) {
					continue;
				}
				String normalised = String.join(" ", tokens(entry));
				if (normalised.isEmpty()) {
					continue;
				}
				(normalised.contains(" ") ? phrases : words).add(normalised);
			}
		}
	}

	public boolean matches(String text) {
		List<String> tokens = tokens(text);
		for (String token : tokens) {
			Pattern p = token.contains("*") ? Pattern.compile(token.replace("*", "[a-z]")) : null;
			for (String word : words) {
				if (p == null ? token.equals(word) : p.matcher(word).matches()) {
					return true;
				}
			}
		}
		String joined = " " + String.join(" ", tokens) + " ";
		return phrases.stream().anyMatch((phrase) -> joined.contains(" " + phrase + " "));
	}

	/** Lower case, look-alike characters mapped to letters, runs of the same letter collapsed, split into words. */
	static List<String> tokens(String text) {
		String s = text.toLowerCase()
			.replace('0', 'o').replace('1', 'i').replace('3', 'e').replace('4', 'a').replace('5', 's')
			.replace('7', 't').replace('@', 'a').replace('$', 's').replace('!', 'i');
		List<String> out = new ArrayList<>();
		for (String raw : s.split("[^a-z*]+")) {
			if (raw.isEmpty() || raw.chars().allMatch((c) -> c == '*')) {
				continue;
			}
			out.add(raw.replaceAll("([a-z])\\1+", "$1"));
		}
		return out;
	}

}
