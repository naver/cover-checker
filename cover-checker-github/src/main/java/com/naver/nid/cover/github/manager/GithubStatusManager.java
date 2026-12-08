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

import com.naver.nid.cover.github.manager.model.CommitStatusCreate;
import lombok.extern.slf4j.Slf4j;
import org.kohsuke.github.GHCommitState;
import org.kohsuke.github.GHRepository;

@Slf4j
public class GithubStatusManager {
	private final GHRepository repository;
	private final String sha;

	GithubStatusManager(GHRepository repository, String sha) {
		this.repository = repository;
		this.sha = sha;
	}

	public void setStatus(CommitStatusCreate status) {
		try {
			repository.createCommitStatus(sha, GHCommitState.valueOf(status.getState().name()),
					status.getTargetUrl(), status.getDescription(), status.getContext());
		} catch (Exception e) {
			String url = String.format("/repos/%s/statuses/%s", repository.getFullName(), sha);
			log.warn("error while set status({}) {}", url, status, e);
		}
	}
}
