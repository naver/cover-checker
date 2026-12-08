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

import org.kohsuke.github.GHIssueComment;
import org.kohsuke.github.GHPullRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.function.Predicate;

public class GithubCommentManager {
	private static final Logger logger = LoggerFactory.getLogger(GithubCommentManager.class);
	private final GHPullRequest pullRequest;

	GithubCommentManager(GHPullRequest pullRequest) {
		this.pullRequest = pullRequest;
	}

	public int deleteComment(Predicate<GHIssueComment> commentPredicate) throws IOException {
		int deleted = 0;
		// Fetch all pages before deleting, since deletion shifts page boundaries.
		for (GHIssueComment comment : pullRequest.listComments().toList()) {
			if (logger.isDebugEnabled()) {
				logger.debug("pre filtered comment {} : {}/{}", authorLogin(comment), comment.getId(), comment.getBody());
			}
			if (commentPredicate.test(comment)) {
				logger.debug("delete comment {} {}", pullRequest.getRepository().getFullName(), comment.getId());
				comment.delete();
				deleted++;
			}
		}
		logger.debug("delete {} comments", deleted);
		return deleted;
	}

	private static String authorLogin(GHIssueComment comment) {
		try {
			return comment.getUser().getLogin();
		} catch (IOException | NullPointerException unavailableAuthor) {
			// Hub4j 1.330 dereferences the embedded user even when the comment has no author.
			return null;
		}
	}

	public void addComment(String comment) throws IOException {
		pullRequest.comment(comment);
	}
}
