package com.krikbuzz.chat;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.krikbuzz.auth.AuthUser;

@RestController
public class ChatController {

	public record ChatRequest(String text) {
	}

	private final ChatService chat;

	public ChatController(ChatService chat) {
		this.chat = chat;
	}

	@PostMapping("/api/matches/{id}/chat")
	@ResponseStatus(HttpStatus.CREATED)
	public ChatService.ChatMessageDto post(@PathVariable String id, @RequestBody ChatRequest req,
			@AuthenticationPrincipal AuthUser user) {
		return chat.post(user.id(), id, req.text());
	}

	@GetMapping("/api/matches/{id}/chat")
	public Map<String, List<ChatService.ChatMessageDto>> recent(@PathVariable String id,
			@RequestParam(defaultValue = "50") int limit) {
		return Map.of("messages", chat.recent(id, limit));
	}

}
