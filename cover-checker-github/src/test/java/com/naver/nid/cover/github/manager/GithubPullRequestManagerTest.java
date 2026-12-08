package com.naver.nid.cover.github.manager;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.naver.nid.cover.checker.model.CommitState;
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

import java.io.IOException;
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
        server.enqueue(json("{\"name\":\"project\",\"full_name\":\"sample/project\",\"owner\":{\"login\":\"sample\"}}"));
        server.enqueue(json("{\"number\":7,\"head\":{\"sha\":\"head-sha\"}}"));
        manager = new GithubPullRequestManager(
                GithubPullRequestManager.connect(server.url("/api/v3").toString(), "test-token"), "sample/project", 7);
        request("GET", REPO);
        request("GET", REPO + "/pulls/7");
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
