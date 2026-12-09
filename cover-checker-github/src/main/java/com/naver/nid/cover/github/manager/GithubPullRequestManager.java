/*
	Copyright 2018 NAVER Corp.

	Licensed under the Apache License, Version 2.0 (the "License");
	you may not use this file except in compliance with the License.
	You may obtain a copy of the License at

		http://www.apache.org/licenses/LICENSE-2.0

	Unless required by applicable law or agreed to in writing, software
	distributed under the License is distributed on an "AS IS" BASIS,
	WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
	See the License for the specific language governing permissions and
	limitations under the License.
 */
package com.naver.nid.cover.github.manager;

import org.kohsuke.github.GHPullRequest;
import org.kohsuke.github.GHRepository;
import org.kohsuke.github.GHUser;
import org.kohsuke.github.GitHub;
import org.kohsuke.github.GitHubBuilder;

import java.io.IOException;

public class GithubPullRequestManager {

	private final GitHub github;
	private final GHPullRequest pullRequest;

	public GithubPullRequestManager(String host, String oauthToken, String repoName, int prNumber) {
		this(connect(apiEndpoint(host), oauthToken), repoName, prNumber);
	}

	static String apiEndpoint(String host) {
		String endpoint = "https://" + host;
		if (!"api.github.com".equalsIgnoreCase(host)) {
			endpoint += "/api/v3";
		}
		return endpoint;
	}

	static GitHub connect(String endpoint, String oauthToken) {
		GitHubBuilder builder = new GitHubBuilder().withEndpoint(endpoint);
		if (oauthToken != null && !oauthToken.isEmpty()) {
			// Installation tokens can access a repository without access to /user.
			builder.withAuthorizationProvider(() -> "token " + oauthToken);
		}
		try {
			return builder.build();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	public GithubPullRequestManager(GitHub github, String repoName, int prNumber) {
		this.github = github;
		try {
			GHRepository repository = github.getRepository(repoName);
			pullRequest = repository.getPullRequest(prNumber);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	public GHUser getUser() throws IOException {
		return github.getMyself();
	}

	public GithubCommentManager commentManager() {
		return new GithubCommentManager(pullRequest);
	}

	public GithubStatusManager statusManager() {
		return new GithubStatusManager(pullRequest.getRepository(), pullRequest.getHead().getSha());
	}

	public GithubCheckManager checkManager() {
		return new GithubCheckManager(pullRequest.getRepository(), pullRequest.getHead().getSha());
	}

	public String blobBaseUrl() {
		GHRepository repository = pullRequest.getRepository();
		if (repository == null || repository.getHtmlUrl() == null
				|| pullRequest.getHead() == null || pullRequest.getHead().getSha() == null) {
			return null;
		}
		String repoUrl = repository.getHtmlUrl().toString();
		while (repoUrl.endsWith("/")) {
			repoUrl = repoUrl.substring(0, repoUrl.length() - 1);
		}
		return repoUrl + "/blob/" + pullRequest.getHead().getSha();
	}

	public GithubDiffManager diffManager() {
		return new GithubDiffManager(pullRequest);
	}
}
