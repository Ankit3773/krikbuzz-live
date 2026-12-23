package com.krikbuzz.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.krikbuzz.auth.JwtService;

import tools.jackson.databind.json.JsonMapper;

/**
 * Who may call what (M1), enforced on the server. Stateless JWT, no sessions, no CSRF (no cookies are used).
 * Anything not listed is denied.
 */
@Configuration
public class SecurityConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder(10);
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwt, JsonMapper json) throws Exception {
		ProblemJsonWriter problems = new ProblemJsonWriter(json);
		http.csrf(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.sessionManagement((s) -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.exceptionHandling((e) -> e.authenticationEntryPoint(problems.unauthorized())
				.accessDeniedHandler(problems.forbidden()))
			.authorizeHttpRequests((auth) -> auth
				// Public
				.requestMatchers(HttpMethod.GET, "/api/health", "/api/matches/**").permitAll()
				.requestMatchers("/api/auth/**").permitAll()
				.requestMatchers(HttpMethod.POST, "/api/matches/*/ask").permitAll()
				.requestMatchers("/ws", "/", "/index.html", "/css/**", "/js/**", "/favicon.ico", "/icons/**", "/error")
				.permitAll()
				// Logged-in fans (and the admin)
				.requestMatchers(HttpMethod.POST, "/api/matches/*/predictions", "/api/matches/*/chat")
				.hasAnyRole("FAN", "ADMIN")
				// Admin only
				.requestMatchers(HttpMethod.POST, "/api/matches/*/simulate").hasRole("ADMIN")
				.anyRequest()
				.denyAll())
			.addFilterBefore(new JwtAuthFilter(jwt), UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

}
