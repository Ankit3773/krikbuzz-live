package com.krikbuzz.common.security;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.krikbuzz.auth.JwtService;

/**
 * Reads "Authorization: Bearer <jwt>". A valid token logs the caller in as ROLE_FAN or ROLE_ADMIN for this
 * request only (stateless). A bad token leaves the request anonymous, so protected routes answer 401.
 * Not a @Component on purpose: it runs only inside the security chain, not a second time as a servlet filter.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

	private final JwtService jwt;

	public JwtAuthFilter(JwtService jwt) {
		this.jwt = jwt;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String header = request.getHeader("Authorization");
		if (header != null && header.startsWith("Bearer ")) {
			jwt.verify(header.substring(7).trim()).ifPresent((user) -> {
				var auth = new UsernamePasswordAuthenticationToken(user, null,
						List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
				SecurityContextHolder.getContext().setAuthentication(auth);
			});
		}
		chain.doFilter(request, response);
	}

}
