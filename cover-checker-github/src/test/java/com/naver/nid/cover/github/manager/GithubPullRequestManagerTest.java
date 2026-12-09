package com.naver.nid.cover.github.manager;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.naver.nid.cover.checker.model.CommitState;
import com.naver.nid.cover.github.manager.model.CheckAnnotationCreate;
import com.naver.nid.cover.github.manager.model.CheckRunCreate;
import com.naver.nid.cover.github.manager.model.CommitStatusCreate;
import com.naver.nid.cover.github.parser.GithubDiffReader;
import com.naver.nid.cover.parser.diff.model.FileType;
import com.naver.nid.cover.parser.diff.model.RawDiff;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kohsuke.github.GHCheckRun;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class GithubPullRequestManagerTest {
    private static final String REPO = "/api/v3/repos/sample/project";
    private static final String FILES = REPO + "/pulls/7/files";
    private static final String COMMENTS = REPO + "/issues/7/comments";
    private final MockWebServer server = new MockWebServer();
    private GithubPullRequestManager manager;

    @BeforeEach
    void setUp() throws Exception {
        server.start();
        server.enqueue(json("{\"name\":\"project\",\"full_name\":\"sample/project\",\"html_url\":\"https://github.com/sample/project\",\"owner\":{\"login\":\"sample\"}}"));
        server.enqueue(json("{\"number\":7,\"head\":{\"sha\":\"head-sha\"}}"));
        manager = new GithubPullRequestManager(
                GithubPullRequestManager.connect(server.url("/api/v3").toString(), "test-token"), "sample/project", 7);
        request("GET", REPO);
        request("GET", REPO + "/pulls/7");
    }

    @Test
    void buildsBlobBaseUrl() {
        assertEquals("https://github.com/sample/project/blob/head-sha", manager.blobBaseUrl());
    }

    @AfterEach
    void tearDown() throws IOException {
        server.shutdown();
    }

    @Test
    void resolvesCliHosts() {
        assertEquals("https://api.github.com", GithubPullRequestManager.apiEndpoint("api.github.com"));
        assertEquals("https://github.example:8443/api/v3", GithubPullRequestManager.apiEndpoint("github.example:8443"));
    }

    @Test
    void getsAuthenticatedUserOnRequest() throws Exception {
        server.enqueue(json("{\"login\":\"sample-user\",\"id\":1}"));
        assertEquals("sample-user", manager.getUser().getLogin());
        request("GET", "/api/v3/user");
    }

    @Test
    void readsPatchAndBinaryAcrossPages() throws Exception {
        firstPage("[{\"filename\":\"A.java\",\"patch\":\"+code\"}]", FILES);
        server.enqueue(json("[{\"filename\":\"image.png\"}]"));
        GithubDiffReader reader = new GithubDiffReader(manager);
        assertTrue(reader.hasNext());
        RawDiff source = reader.next();
        assertEquals("A.java", source.getFileName());
        assertEquals("+code", source.getRawDiffLine(0));
        RawDiff binary = reader.next();
        assertEquals("image.png", binary.getFileName());
        assertEquals(FileType.BINARY, binary.getType());
        assertFalse(reader.hasNext());
        request("GET", FILES);
        request("GET", FILES + "?page=2");
    }

    @Test
    void replacesOnlyMatchingCommentsAfterFetchingAllPages() throws Exception {
        firstPage("[{\"id\":10,\"body\":\"report\",\"user\":{\"login\":\"bot\"}},{\"id\":11,\"body\":\"keep\"}]", COMMENTS);
        server.enqueue(json("[{\"id\":12,\"body\":\"report\",\"user\":{\"login\":\"former-user\"}}]"));
        server.enqueue(json("{\"login\":\"bot\"}"));
        server.enqueue(new MockResponse().setResponseCode(204));
        server.enqueue(json("{}").setResponseCode(404));
        server.enqueue(new MockResponse().setResponseCode(204));
        server.enqueue(json("{\"id\":13,\"body\":\"new report\"}"));

        GithubCommentManager comments = manager.commentManager();
        assertEquals(2, comments.deleteComment(c -> c.getBody().equals("report")));
        comments.addComment("new report");

        request("GET", COMMENTS);
        request("GET", COMMENTS + "?page=2");
        request("GET", "/api/v3/users/bot");
        request("DELETE", REPO + "/issues/comments/10");
        request("GET", "/api/v3/users/former-user");
        request("DELETE", REPO + "/issues/comments/12");
        assertEquals("new report", body(request("POST", COMMENTS)).get("body").getAsString());
    }

    @Test
    void writesCoverageStatusToPullRequestHead() throws Exception {
        server.enqueue(json("{}"));
        manager.statusManager().setStatus(CommitStatusCreate.builder().state(CommitState.SUCCESS)
                .description("0 / 0 (100%) - pass").context("coverchecker").build());

        JsonObject status = body(request("POST", REPO + "/statuses/head-sha"));
        assertEquals("success", status.get("state").getAsString());
        assertEquals("coverchecker", status.get("context").getAsString());
        assertEquals("0 / 0 (100%) - pass", status.get("description").getAsString());
    }

    @Test
    void createsCheckRunWithGroupedUncoveredAnnotations() throws Exception {
        server.enqueue(json("{\"id\":101}"));
        manager.checkManager().createCheckRun(CheckRunCreate.builder()
                .name("coverchecker")
                .conclusion(GHCheckRun.Conclusion.FAILURE)
                .title("1 / 4 (25%) - fail")
                .summary("coverage summary")
                .text("#### Uncovered lines\n\n```java\n10 | foo();\n```")
                .annotations(Arrays.asList(
                        CheckAnnotationCreate.builder()
                                .path("src/main/java/Foo.java")
                                .startLine(10)
                                .endLine(12)
                                .annotationLevel(GHCheckRun.AnnotationLevel.WARNING)
                                .message("Lines 10-12 are not covered by tests")
                                .build(),
                        CheckAnnotationCreate.builder()
                                .path("src/main/java/Foo.java")
                                .startLine(15)
                                .endLine(15)
                                .annotationLevel(GHCheckRun.AnnotationLevel.WARNING)
                                .message("Line 15 is not covered by tests")
                                .build()))
                .build());

        JsonObject checkRun = body(request("POST", REPO + "/check-runs"));
        assertEquals("coverchecker", checkRun.get("name").getAsString());
        assertEquals("head-sha", checkRun.get("head_sha").getAsString());
        assertEquals("completed", checkRun.get("status").getAsString());
        assertEquals("failure", checkRun.get("conclusion").getAsString());

        JsonObject output = checkRun.getAsJsonObject("output");
        assertEquals("1 / 4 (25%) - fail", output.get("title").getAsString());
        assertEquals("coverage summary", output.get("summary").getAsString());
        assertEquals("#### Uncovered lines\n\n```java\n10 | foo();\n```", output.get("text").getAsString());

        JsonArray annotations = output.getAsJsonArray("annotations");
        assertEquals(2, annotations.size());

        JsonObject first = annotations.get(0).getAsJsonObject();
        assertEquals("src/main/java/Foo.java", first.get("path").getAsString());
        assertEquals(10, first.get("start_line").getAsInt());
        assertEquals(12, first.get("end_line").getAsInt());
        assertEquals("warning", first.get("annotation_level").getAsString());
        assertEquals("Lines 10-12 are not covered by tests", first.get("message").getAsString());

        JsonObject second = annotations.get(1).getAsJsonObject();
        assertEquals("src/main/java/Foo.java", second.get("path").getAsString());
        assertEquals(15, second.get("start_line").getAsInt());
        assertEquals(15, second.get("end_line").getAsInt());
        assertEquals("warning", second.get("annotation_level").getAsString());
        assertEquals("Line 15 is not covered by tests", second.get("message").getAsString());
    }

    @Test
    void doesNotThrowWhenCheckRunApiReturnsForbidden() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(403).setBody("{\"message\":\"Resource not accessible by integration\"}"));
        assertDoesNotThrow(() -> manager.checkManager().createCheckRun(CheckRunCreate.builder()
                .name("coverchecker")
                .conclusion(GHCheckRun.Conclusion.SUCCESS)
                .title("0 / 0 (100%) - pass")
                .summary("summary")
                .annotations(Collections.emptyList())
                .build()));
        request("POST", REPO + "/check-runs");
    }

    @Test
    void truncatesOverlongCheckRunTitleSummaryAndText() {
        String longTitle = String.join("", Collections.nCopies(300, "a"));
        String longSummary = String.join("", Collections.nCopies(70000, "b"));
        String longText = String.join("", Collections.nCopies(70000, "c"));
        CheckRunCreate checkRun = CheckRunCreate.builder()
                .name("coverchecker")
                .conclusion(GHCheckRun.Conclusion.SUCCESS)
                .title(longTitle)
                .summary(longSummary)
                .text(longText)
                .build();

        assertEquals(255, checkRun.getTitle().length());
        assertTrue(checkRun.getTitle().endsWith("..."));
        assertEquals(65535, checkRun.getSummary().length());
        assertTrue(checkRun.getSummary().endsWith("..."));
        assertEquals(65535, checkRun.getText().length());
        assertTrue(checkRun.getText().endsWith("..."));
    }

    private static JsonObject body(RecordedRequest request) {
        return new JsonParser().parse(request.getBody().readUtf8()).getAsJsonObject();
    }

    private static MockResponse json(String body) {
        return new MockResponse().setHeader("Content-Type", "application/json").setBody(body);
    }

    private void firstPage(String body, String path) {
        server.enqueue(json(body).setHeader("Link", "<" + server.url(path + "?page=2") + ">; rel=\"next\""));
    }

    private RecordedRequest request(String method, String path) throws InterruptedException {
        RecordedRequest req = server.takeRequest(2, TimeUnit.SECONDS);
        assertNotNull(req);
        assertEquals(method, req.getMethod());
        assertEquals(path, req.getPath());
        assertEquals("token test-token", req.getHeader("Authorization"));
        return req;
    }
}
