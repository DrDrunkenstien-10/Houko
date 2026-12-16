package com.houko.houko.preference;

import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/follows")
class MyFollowsController {

	private final UserFollowService userFollowService;

	MyFollowsController(UserFollowService userFollowService) {
		this.userFollowService = userFollowService;
	}

	@GetMapping
	MyFollowsResponse get(@AuthenticationPrincipal Jwt jwt) {
		return new MyFollowsResponse(userFollowService.getFollows(jwt.getSubject()));
	}

	@PutMapping
	MyFollowsResponse replace(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FollowEntitiesRequest request) {
		return new MyFollowsResponse(userFollowService.replaceFollows(jwt.getSubject(), request.entityIds()));
	}

}
