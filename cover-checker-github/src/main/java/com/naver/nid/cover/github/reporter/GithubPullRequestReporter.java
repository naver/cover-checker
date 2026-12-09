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
package com.naver.nid.cover.github.reporter;

import com.naver.nid.cover.checker.model.CommitState;
import com.naver.nid.cover.checker.model.LineRange;
import com.naver.nid.cover.checker.model.NewCoverageCheckReport;
import com.naver.nid.cover.checker.model.NewCoverageCheckResult;
import com.naver.nid.cover.checker.model.NewCoveredFile;
import com.naver.nid.cover.github.manager.GithubCheckManager;
import com.naver.nid.cover.github.manager.GithubCommentManager;
import com.naver.nid.cover.github.manager.GithubPullRequestManager;
import com.naver.nid.cover.github.manager.GithubStatusManager;
import com.naver.nid.cover.github.manager.model.CheckAnnotationCreate;
import com.naver.nid.cover.github.manager.model.CheckRunCreate;
import com.naver.nid.cover.github.manager.model.CommitStatusCreate;
import com.naver.nid.cover.reporter.Reporter;
import com.naver.nid.cover.reporter.exception.ReportException;
import org.kohsuke.github.GHCheckRun;
import org.kohsuke.github.GHIssueComment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.ExpressionContext;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.io.IOException;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

public class GithubPullRequestReporter implements Reporter {
    private static final Logger logger = LoggerFactory.getLogger(GithubPullRequestReporter.class);

    private static final String REPORT_HEADER = "[PR Coverage check]";
    private static final String CHECK_NAME = "coverchecker";
    private static final int MAX_CHECK_TEXT_LENGTH = 65000;
    private static final Map<String, String> LANGUAGE_BY_EXTENSION = createLanguageByExtension();

    private static Map<String, String> createLanguageByExtension() {
        Map<String, String> map = new HashMap<>();
        map.put("java", "java");
        map.put("kt", "kotlin");
        map.put("kts", "kotlin");
        map.put("groovy", "groovy");
        map.put("gradle", "groovy");
        map.put("scala", "scala");
        map.put("js", "javascript");
        map.put("jsx", "javascript");
        map.put("mjs", "javascript");
        map.put("cjs", "javascript");
        map.put("ts", "typescript");
        map.put("tsx", "typescript");
        map.put("py", "python");
        map.put("go", "go");
        map.put("rs", "rust");
        map.put("rb", "ruby");
        map.put("php", "php");
        map.put("cs", "csharp");
        map.put("cpp", "cpp");
        map.put("cc", "cpp");
        map.put("cxx", "cpp");
        map.put("hpp", "cpp");
        map.put("h", "cpp");
        map.put("c", "c");
        map.put("swift", "swift");
        map.put("sh", "bash");
        map.put("bash", "bash");
        map.put("zsh", "bash");
        return Collections.unmodifiableMap(map);
    }

    private TemplateEngine templateEngine;

    private GithubPullRequestManager manager;
    private GithubCommentManager commentManager;
    private GithubStatusManager statusManager;
    private GithubCheckManager checkManager;

    public GithubPullRequestReporter(GithubPullRequestManager manager) {
        githubInit(manager);
        templateInit();
    }

    private void githubInit(GithubPullRequestManager manager) {
        this.manager = manager;
        this.commentManager = manager.commentManager();
        this.statusManager = manager.statusManager();
        this.checkManager = manager.checkManager();
    }

    private void templateInit() {
        ClassLoaderTemplateResolver templateResolver = new ClassLoaderTemplateResolver();
        templateResolver.setTemplateMode(TemplateMode.TEXT);
        templateResolver.setPrefix("/templates/");
        templateResolver.setSuffix(".md");
        templateResolver.setCacheable(false);

        templateEngine = new TemplateEngine();
        templateEngine.setTemplateResolver(templateResolver);
    }

    @Override
    public void report(NewCoverageCheckReport result) {
        logger.debug("report {}", result);


        String comment = getComment(result);
        CommitStatusCreate commitStatus = getCommitStatus(result);
        CheckRunCreate checkRun = getCheckRun(result, comment);

        logger.debug("result comment {}", comment);
        logger.debug("result commit status {}", commitStatus);
        logger.debug("result check run {}", checkRun);
        try {
            commentManager.deleteComment(oldReport());
            commentManager.addComment(comment);
            logger.debug("add comment {}", comment);

            statusManager.setStatus(commitStatus);
            if (checkManager != null) {
                checkManager.createCheckRun(checkRun);
            }
        } catch (IOException e) {
            throw new ReportException(e);
        }
    }

    private CommitStatusCreate getCommitStatus(NewCoverageCheckReport result) {
        if (result.getError() != null) {
            return CommitStatusCreate.builder()
                    .state(CommitState.ERROR)
                    .description("error - " + result.getError().getMessage())
                    .context(CHECK_NAME).build();
        } else {
            return CommitStatusCreate.builder()
                    .state(result.result().githubState)
                    .description(String.format("%d / %d (%d%%) - %s", result.getCoveredNewLine(), result.getTotalNewLine(), result.getCoverage(), result.result()))
                    .context(CHECK_NAME).build();
        }
    }

    private CheckRunCreate getCheckRun(NewCoverageCheckReport result, String comment) {
        if (result.getError() != null) {
            return CheckRunCreate.builder()
                    .name(CHECK_NAME)
                    .conclusion(GHCheckRun.Conclusion.FAILURE)
                    .title("error - " + result.getError().getMessage())
                    .summary(comment)
                    .annotations(Collections.emptyList())
                    .build();
        }

        return CheckRunCreate.builder()
                .name(CHECK_NAME)
                .conclusion(toConclusion(result.result()))
                .title(String.format("%d / %d (%d%%) - %s", result.getCoveredNewLine(), result.getTotalNewLine(), result.getCoverage(), result.result()))
                .summary(comment)
                .text(getUncoveredCodeText(result.getCoveredFilesInfo()))
                .annotations(getAnnotations(result.getCoveredFilesInfo()))
                .build();
    }

    private GHCheckRun.Conclusion toConclusion(NewCoverageCheckResult checkResult) {
        switch (checkResult) {
            case PASS:
                return GHCheckRun.Conclusion.SUCCESS;
            case CHECK:
                return GHCheckRun.Conclusion.NEUTRAL;
            case FAIL:
            case ERROR:
            default:
                return GHCheckRun.Conclusion.FAILURE;
        }
    }

    private List<CheckAnnotationCreate> getAnnotations(List<NewCoveredFile> files) {
        if (files == null || files.isEmpty()) {
            return Collections.emptyList();
        }

        List<CheckAnnotationCreate> annotations = new ArrayList<>();
        for (NewCoveredFile file : files) {
            if (file.getName() == null) {
                continue;
            }
            String path = toGithubPath(file.getName());
            for (LineRange range : file.getUncoveredLineRanges()) {
                String message = range.getStartLine() == range.getEndLine()
                        ? String.format("Line %d is not covered by tests", range.getStartLine())
                        : String.format("Lines %d-%d are not covered by tests", range.getStartLine(), range.getEndLine());
                annotations.add(CheckAnnotationCreate.builder()
                        .path(path)
                        .startLine(range.getStartLine())
                        .endLine(range.getEndLine())
                        .annotationLevel(GHCheckRun.AnnotationLevel.WARNING)
                        .message(message)
                        .build());
            }
        }
        return annotations;
    }

    private String toGithubPath(Path path) {
        String normalized = path.toString().replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }

    private String getUncoveredCodeText(List<NewCoveredFile> files) {
        if (files == null || files.isEmpty()) {
            return null;
        }

        String blobBaseUrl = manager != null ? manager.blobBaseUrl() : null;
        StringBuilder sb = new StringBuilder("#### Uncovered lines\n");
        boolean hasUncovered = false;

        for (NewCoveredFile file : files) {
            if (file.getName() == null) {
                continue;
            }
            List<LineRange> ranges = file.getUncoveredLineRanges();
            if (ranges.isEmpty()) {
                continue;
            }

            String path = toGithubPath(file.getName());
            String lang = languageFromPath(path);
            Map<Integer, String> contents = file.getUncoveredLineContents();
            boolean fileHeadingPending = true;

            for (LineRange range : ranges) {
                StringBuilder block = new StringBuilder();
                if (fileHeadingPending) {
                    block.append("\n##### `").append(path).append("`\n");
                    fileHeadingPending = false;
                }

                String label = range.getStartLine() == range.getEndLine()
                        ? "Line " + range.getStartLine()
                        : "Lines " + range.getStartLine() + "-" + range.getEndLine();
                String anchor = range.getStartLine() == range.getEndLine()
                        ? "#L" + range.getStartLine()
                        : "#L" + range.getStartLine() + "-L" + range.getEndLine();

                if (blobBaseUrl != null) {
                    block.append("\n- [**").append(label).append("**](")
                            .append(blobBaseUrl).append("/").append(path).append(anchor).append(")\n");
                } else {
                    block.append("\n- **").append(label).append("**\n");
                }

                if (hasSnippetContent(contents, range)) {
                    int width = String.valueOf(range.getEndLine()).length();
                    List<String> snippetLines = new ArrayList<>();
                    for (int lineNum = range.getStartLine(); lineNum <= range.getEndLine(); lineNum++) {
                        snippetLines.add(String.format("%" + width + "d | %s", lineNum, contents.getOrDefault(lineNum, "")));
                    }
                    String fence = codeFence(snippetLines);
                    block.append(fence).append(lang).append('\n')
                            .append(String.join("\n", snippetLines)).append('\n')
                            .append(fence).append('\n');
                }

                if (sb.length() + block.length() > MAX_CHECK_TEXT_LENGTH) {
                    sb.append("\n_... (truncated)_\n");
                    return sb.toString().trim();
                }

                sb.append(block);
                hasUncovered = true;
            }
        }

        return hasUncovered ? sb.toString().trim() : null;
    }

    private boolean hasSnippetContent(Map<Integer, String> contents, LineRange range) {
        if (contents == null || contents.isEmpty()) {
            return false;
        }
        for (int lineNum = range.getStartLine(); lineNum <= range.getEndLine(); lineNum++) {
            if (contents.containsKey(lineNum)) {
                return true;
            }
        }
        return false;
    }

    private String languageFromPath(String path) {
        int lastSlash = path.lastIndexOf('/');
        int lastDot = path.lastIndexOf('.');
        if (lastDot <= lastSlash || lastDot == path.length() - 1) {
            return "";
        }
        String ext = path.substring(lastDot + 1).toLowerCase(Locale.ROOT);
        return LANGUAGE_BY_EXTENSION.getOrDefault(ext, "");
    }

    private String codeFence(List<String> lines) {
        int maxBackticks = 2;
        for (String line : lines) {
            int run = 0;
            for (int i = 0; i < line.length(); i++) {
                if (line.charAt(i) == '`') {
                    run++;
                    if (run > maxBackticks) {
                        maxBackticks = run;
                    }
                } else {
                    run = 0;
                }
            }
        }
        StringBuilder fence = new StringBuilder(maxBackticks + 1);
        for (int i = 0; i <= maxBackticks; i++) {
            fence.append('`');
        }
        return fence.toString();
    }

    private String getComment(NewCoverageCheckReport result) {
        if (result.getError() != null) {
            Map<String, Object> templateParams = new HashMap<>();
            templateParams.put("title", REPORT_HEADER);
            templateParams.put("error", result.getError().getMessage());
            templateParams.put("icon", result.result().icon);
            return bind("error", templateParams);
        }

        String resultString = result.result().toString();
        Map<String, Object> templateParams = new HashMap<>();
        templateParams.put("title", REPORT_HEADER);
        templateParams.put("result", resultString);
        templateParams.put("icon", result.result().icon);
        templateParams.put("covered", result.getCoveredNewLine());
        templateParams.put("total", result.getTotalNewLine());
        templateParams.put("percent", result.getCoverage());
        templateParams.put("time", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        templateParams.put("detail", result.getCoveredFilesInfo());

        return bind("result", templateParams);
    }

    private String bind(String templateName, Map<String, Object> templateParams) {
        return templateEngine.process(templateName, new ExpressionContext(templateEngine.getConfiguration(), Locale.US, templateParams));
    }


    Predicate<GHIssueComment> oldReport() {
        return c -> c.getBody().contains(REPORT_HEADER);
    }

}
