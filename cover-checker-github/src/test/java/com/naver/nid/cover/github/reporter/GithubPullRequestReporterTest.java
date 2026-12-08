package com.naver.nid.cover.github.reporter;

import com.naver.nid.cover.checker.model.CommitState;
import com.naver.nid.cover.checker.model.NewCoverageCheckReport;
import com.naver.nid.cover.checker.model.NewCoveredFile;
import com.naver.nid.cover.github.manager.GithubCheckManager;
import com.naver.nid.cover.github.manager.GithubCommentManager;
import com.naver.nid.cover.github.manager.GithubPullRequestManager;
import com.naver.nid.cover.github.manager.GithubStatusManager;
import com.naver.nid.cover.github.manager.model.CheckAnnotationCreate;
import com.naver.nid.cover.github.manager.model.CheckRunCreate;
import com.naver.nid.cover.github.manager.model.CommitStatusCreate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.kohsuke.github.GHCheckRun;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GithubPullRequestReporterTest {

	private static final String COMMENT_WITH_FILE = ("#### [PR Coverage check]\n" +
			"\n" +
			":heart_eyes: **pass** : 2 / 3 (66.67%)\n" +
			"\n" +
			"\n" +
			"\n\n" +
			"#### file detail\n" +
			"\n" +
			"|   |path|covered line|new line|coverage|\n" +
			"|----|----|----|----|----|\n" +
			"|:large_blue_circle:|test.java|50|100|50.00%|\n" +
			"|:large_blue_circle:|test2.java|50|100|50.00%|\n\n\n").replace("\n", System.lineSeparator());

	private static final String COMMENT_WITH_CONFUSE = ("#### [PR Coverage check]\n" +
			"\n" +
			":confused: **check** : 2 / 3 (66.67%)\n" +
			"\n" +
			"\n" +
			"\n\n" +
			"#### file detail\n" +
			"\n" +
			"|   |path|covered line|new line|coverage|\n" +
			"|----|----|----|----|----|\n" +
			"|:large_blue_circle:|test.java|50|100|50.00%|\n" +
			"|:red_circle:|test2.java|30|100|30.00%|\n\n\n").replace("\n", System.lineSeparator());

	private static final String COMMENT_WITHOUT_FILE = ("#### [PR Coverage check]\n" +
			"\n\n" +
			":heart_eyes: **pass** : 0 / 0 (0%)\n\n\n").replace("\n", System.lineSeparator());

	private static final String COMMENT_ERROR = ("#### [PR Coverage check]\n" +
			"\n" +
			"coverage check fail. please retry. :fearful:\n" +
			"\n" +
			"[Please let me know](https://github.com/naver/cover-checker/issues/new) when error again.\n" +
			"\n" +
			"test error").replace("\n", System.lineSeparator());

	private GithubPullRequestManager mockPrManager;
	private GithubCommentManager mockCommentManager;
	private GithubStatusManager mockStatusManager;
	private GithubCheckManager mockCheckManager;

	@BeforeEach
	public void init() throws IOException {
		mockPrManager = mock(GithubPullRequestManager.class);
		mockCommentManager = mock(GithubCommentManager.class);
		mockStatusManager = mock(GithubStatusManager.class);
		mockCheckManager = mock(GithubCheckManager.class);

		when(mockPrManager.commentManager()).thenReturn(mockCommentManager);
		when(mockPrManager.statusManager()).thenReturn(mockStatusManager);
		when(mockPrManager.checkManager()).thenReturn(mockCheckManager);
	}

	@Test
	public void reportTest() throws IOException {
		GithubPullRequestReporter reporter = new GithubPullRequestReporter(mockPrManager);
		when(mockCommentManager.deleteComment(reporter.oldReport())).thenReturn(1);
		doNothing().when(mockCommentManager).addComment(COMMENT_WITH_FILE);

		CommitStatusCreate commitStatus = CommitStatusCreate.builder()
				.state(CommitState.SUCCESS)
				.description("2 / 3 (66%) - pass")
				.context("coverchecker").build();
		doNothing().when(mockStatusManager).setStatus(commitStatus);

		NewCoverageCheckReport result = NewCoverageCheckReport.builder()
				.totalNewLine(3)
				.coveredNewLine(2)
				.threshold(50)
				.coveredFilesInfo(Arrays.asList(NewCoveredFile.builder().name(Paths.get("test.java")).addedLine(100).addedCoverLine(50).build(),
						NewCoveredFile.builder().name(Paths.get("test2.java")).addedLine(100).addedCoverLine(50).build()))
				.build();

		reporter.report(result);

		verify(mockCommentManager).addComment(COMMENT_WITH_FILE);
		verify(mockStatusManager).setStatus(commitStatus);
		verify(mockCheckManager).createCheckRun(CheckRunCreate.builder()
				.name("coverchecker")
				.conclusion(GHCheckRun.Conclusion.SUCCESS)
				.title("2 / 3 (66%) - pass")
				.summary(COMMENT_WITH_FILE)
				.annotations(Collections.emptyList())
				.build());
	}


	@Test
	public void reportConfuseTest() throws IOException {
		GithubPullRequestReporter reporter = new GithubPullRequestReporter(mockPrManager);
		when(mockCommentManager.deleteComment(reporter.oldReport())).thenReturn(1);
		doNothing().when(mockCommentManager).addComment(COMMENT_WITH_CONFUSE);

		CommitStatusCreate commitStatus = CommitStatusCreate.builder()
				.state(CommitState.PENDING)
				.description("2 / 3 (66%) - check")
				.context("coverchecker").build();
		doNothing().when(mockStatusManager).setStatus(commitStatus);

		NewCoverageCheckReport result = NewCoverageCheckReport.builder()
				.totalNewLine(3)
				.coveredNewLine(2)
				.threshold(50)
				.coveredFilesInfo(Arrays.asList(NewCoveredFile.builder().name(Paths.get("test.java")).addedLine(100).addedCoverLine(50).build(),
						NewCoveredFile.builder().name(Paths.get("test2.java")).addedLine(100).addedCoverLine(30).build()))
				.build();
		result.setFileThreshold(50);

		reporter.report(result);

		verify(mockCommentManager).addComment(COMMENT_WITH_CONFUSE);
		verify(mockStatusManager).setStatus(commitStatus);
		verify(mockCheckManager).createCheckRun(CheckRunCreate.builder()
				.name("coverchecker")
				.conclusion(GHCheckRun.Conclusion.NEUTRAL)
				.title("2 / 3 (66%) - check")
				.summary(COMMENT_WITH_CONFUSE)
				.annotations(Collections.emptyList())
				.build());
	}

	@Test
	public void reportNoneSourceTest() throws IOException {
		GithubPullRequestReporter reporter = new GithubPullRequestReporter(mockPrManager);
		when(mockCommentManager.deleteComment(reporter.oldReport())).thenReturn(1);
		doNothing().when(mockCommentManager).addComment(COMMENT_WITHOUT_FILE);

		CommitStatusCreate commitStatus = CommitStatusCreate.builder()
				.state(CommitState.SUCCESS)
				.description("0 / 0 (100%) - pass")
				.context("coverchecker").build();
		doNothing().when(mockStatusManager).setStatus(commitStatus);

		NewCoverageCheckReport result = NewCoverageCheckReport.builder()
				.totalNewLine(0)
				.coveredNewLine(0)
				.threshold(50)
				.build();

		reporter.report(result);

		verify(mockCommentManager).addComment(COMMENT_WITHOUT_FILE);
		verify(mockStatusManager).setStatus(commitStatus);
		verify(mockCheckManager).createCheckRun(CheckRunCreate.builder()
				.name("coverchecker")
				.conclusion(GHCheckRun.Conclusion.SUCCESS)
				.title("0 / 0 (100%) - pass")
				.summary(COMMENT_WITHOUT_FILE)
				.annotations(Collections.emptyList())
				.build());
	}

	@Test
	public void reportError() throws IOException {
		GithubPullRequestReporter reporter = new GithubPullRequestReporter(mockPrManager);
		when(mockCommentManager.deleteComment(reporter.oldReport())).thenReturn(1);

		doNothing().when(mockCommentManager).addComment(COMMENT_ERROR);
		CommitStatusCreate commitStatus = CommitStatusCreate.builder()
				.state(CommitState.ERROR)
				.description("error - test error")
				.context("coverchecker").build();
		doNothing().when(mockStatusManager).setStatus(commitStatus);

		NewCoverageCheckReport result = NewCoverageCheckReport.builder()
				.error(new Exception("test error"))
				.build();
		reporter.report(result);


		verify(mockCommentManager).addComment(COMMENT_ERROR);
		verify(mockStatusManager).setStatus(commitStatus);
		verify(mockCheckManager).createCheckRun(CheckRunCreate.builder()
				.name("coverchecker")
				.conclusion(GHCheckRun.Conclusion.FAILURE)
				.title("error - test error")
				.summary(COMMENT_ERROR)
				.annotations(Collections.emptyList())
				.build());
	}

	@Test
	public void reportFailWithGroupedUncoveredLineAnnotationsTest() throws IOException {
		GithubPullRequestReporter reporter = new GithubPullRequestReporter(mockPrManager);
		when(mockCommentManager.deleteComment(reporter.oldReport())).thenReturn(1);

		NewCoverageCheckReport result = NewCoverageCheckReport.builder()
				.totalNewLine(10)
				.coveredNewLine(4)
				.threshold(80)
				.coveredFilesInfo(Arrays.asList(
						NewCoveredFile.builder()
								.name(Paths.get("module\\src\\main\\java\\Foo.java"))
								.addedLine(8)
								.addedCoverLine(2)
								.uncoveredLines(Arrays.asList(10, 11, 12, 15, 20, 21))
								.build(),
						NewCoveredFile.builder()
								.name(Paths.get("module/src/main/java/Bar.java"))
								.addedLine(2)
								.addedCoverLine(2)
								.build()))
				.build();

		reporter.report(result);

		verify(mockCheckManager).createCheckRun(argThat(checkRun ->
				"coverchecker".equals(checkRun.getName())
						&& checkRun.getConclusion() == GHCheckRun.Conclusion.FAILURE
						&& "4 / 10 (40%) - fail".equals(checkRun.getTitle())
						&& checkRun.getAnnotations().equals(Arrays.asList(
						CheckAnnotationCreate.builder()
								.path("module/src/main/java/Foo.java")
								.startLine(10)
								.endLine(12)
								.annotationLevel(GHCheckRun.AnnotationLevel.WARNING)
								.message("Lines 10-12 are not covered by tests")
								.build(),
						CheckAnnotationCreate.builder()
								.path("module/src/main/java/Foo.java")
								.startLine(15)
								.endLine(15)
								.annotationLevel(GHCheckRun.AnnotationLevel.WARNING)
								.message("Line 15 is not covered by tests")
								.build(),
						CheckAnnotationCreate.builder()
								.path("module/src/main/java/Foo.java")
								.startLine(20)
								.endLine(21)
								.annotationLevel(GHCheckRun.AnnotationLevel.WARNING)
								.message("Lines 20-21 are not covered by tests")
								.build()))));
	}
}