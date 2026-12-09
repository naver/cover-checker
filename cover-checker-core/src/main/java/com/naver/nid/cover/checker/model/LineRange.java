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
package com.naver.nid.cover.checker.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LineRange {
	private int startLine;
	private int endLine;

	public static List<LineRange> groupContiguous(Collection<Integer> lines) {
		if (lines == null || lines.isEmpty()) {
			return Collections.emptyList();
		}

		List<Integer> sortedLines = lines.stream()
				.filter(Objects::nonNull)
				.distinct()
				.sorted()
				.collect(Collectors.toList());

		if (sortedLines.isEmpty()) {
			return Collections.emptyList();
		}

		List<LineRange> ranges = new ArrayList<>();
		int start = sortedLines.get(0);
		int end = start;

		for (int i = 1; i < sortedLines.size(); i++) {
			int line = sortedLines.get(i);
			if (line == end + 1) {
				end = line;
			} else {
				ranges.add(new LineRange(start, end));
				start = line;
				end = line;
			}
		}
		ranges.add(new LineRange(start, end));

		return ranges;
	}
}
