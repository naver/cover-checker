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

import com.naver.nid.cover.github.manager.model.CheckAnnotationCreate;
import com.naver.nid.cover.github.manager.model.CheckRunCreate;
import lombok.extern.slf4j.Slf4j;
import org.kohsuke.github.GHCheckRun;
import org.kohsuke.github.GHCheckRunBuilder;
import org.kohsuke.github.GHRepository;

import java.util.Date;

@Slf4j
public class GithubCheckManager {
	private final GHRepository repository;
	private final String sha;

	GithubCheckManager(GHRepository repository, String sha) {
		this.repository = repository;
		this.sha = sha;
	}

	public void createCheckRun(CheckRunCreate checkRun) {
		try {
			GHCheckRunBuilder.Output output = new GHCheckRunBuilder.Output(checkRun.getTitle(), checkRun.getSummary());
			if (checkRun.getText() != null && !checkRun.getText().isEmpty()) {
				output.withText(checkRun.getText());
			}
			if (checkRun.getAnnotations() != null) {
				for (CheckAnnotationCreate annotation : checkRun.getAnnotations()) {
					output.add(new GHCheckRunBuilder.Annotation(
							annotation.getPath(),
							annotation.getStartLine(),
							annotation.getEndLine(),
							annotation.getAnnotationLevel(),
							annotation.getMessage()));
				}
			}

			repository.createCheckRun(checkRun.getName(), sha)
					.withStatus(GHCheckRun.Status.COMPLETED)
					.withCompletedAt(new Date())
					.withConclusion(checkRun.getConclusion())
					.add(output)
					.create();
		} catch (Exception e) {
			String url = String.format("/repos/%s/check-runs", repository.getFullName());
			log.warn("error while create check run({}) {}", url, checkRun, e);
		}
	}
}
