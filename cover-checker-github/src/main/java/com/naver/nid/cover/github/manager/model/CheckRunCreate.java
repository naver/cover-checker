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
package com.naver.nid.cover.github.manager.model;

import lombok.Builder;
import lombok.Data;
import org.kohsuke.github.GHCheckRun;

import java.util.Collections;
import java.util.List;

@Data
@Builder
public class CheckRunCreate {
	private final String name;
	private final GHCheckRun.Conclusion conclusion;
	private final String title;
	private final String summary;
	private final String text;
	@Builder.Default
	private final List<CheckAnnotationCreate> annotations = Collections.emptyList();

	public String getTitle() {
		if (title != null && title.length() > 255) {
			return title.substring(0, 252) + "...";
		}
		return title;
	}

	public String getSummary() {
		if (summary != null && summary.length() > 65535) {
			return summary.substring(0, 65532) + "...";
		}
		return summary;
	}

	public String getText() {
		if (text != null && text.length() > 65535) {
			return text.substring(0, 65532) + "...";
		}
		return text;
	}
}
