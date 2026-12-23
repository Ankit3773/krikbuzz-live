package com.krikbuzz.ai;

import java.util.Optional;

/**
 * The only way the app talks to an LLM. Never throws: empty means "no usable answer" (all providers failed,
 * timed out, over budget, or no key configured), and every caller has a non-AI fallback for that.
 */
public interface LlmClient {

	Optional<String> complete(LlmJob job, String system, String user);

}
