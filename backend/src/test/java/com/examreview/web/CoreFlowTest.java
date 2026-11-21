package com.examreview.web;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.examreview.entity.ReviewAttempt;
import com.examreview.mapper.AttemptMapper;
import com.examreview.mapper.QuestionMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CoreFlowTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired QuestionMapper questionMapper;
    @Autowired AttemptMapper attemptMapper;

    @Test
    void registerLoginRefreshLogoutAndIsolation() throws Exception {
        String username = "stu_" + UUID.randomUUID().toString().substring(0, 8);
        JsonNode registered = body(mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"pass1234\",\"timezone\":\"Asia/Shanghai\"}"))
                .andExpect(status().isOk()).andReturn());
        String access = registered.path("data").path("accessToken").asText();
        String refresh = registered.path("data").path("refreshToken").asText();
        assertFalse(registered.path("data").path("user").path("mustChangePassword").asBoolean());

        JsonNode refreshed = body(mvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk()).andReturn());
        String access2 = refreshed.path("data").path("accessToken").asText();
        String refresh2 = refreshed.path("data").path("refreshToken").asText();
        assertNotEquals(refresh, refresh2);

        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + access2)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refresh2 + "\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + access2)).andExpect(status().isUnauthorized());

        String other = token("other_" + UUID.randomUUID().toString().substring(0, 8));
        String owner = token("owner_" + UUID.randomUUID().toString().substring(0, 8));
        String questionId = createQuestion(owner);
        mvc.perform(get("/api/questions/" + questionId).header("Authorization", "Bearer " + other))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + owner)).andExpect(status().isForbidden());
    }

    @Test
    void reviewIsIdempotentAndArchiveKeepsRows() throws Exception {
        String token = token("rev_" + UUID.randomUUID().toString().substring(0, 8));
        String questionId = createQuestion(token);
        JsonNode detail = body(mvc.perform(get("/api/questions/" + questionId).header("Authorization", "Bearer " + token)).andReturn());
        int version = detail.path("data").path("version").asInt();
        mvc.perform(post("/api/questions/" + questionId + "/confirm").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version + "}")).andExpect(status().isOk());
        mvc.perform(put("/api/questions/" + questionId + "/knowledge").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + (version + 1) + ",\"knowledgePointIds\":[\"201\"]}"))
                .andExpect(status().isOk());
        JsonNode plan = body(mvc.perform(post("/api/review/plans").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"questionIds\":[\"" + questionId + "\"]}"))
                .andExpect(status().isOk()).andReturn());
        String scheduleId = plan.path("data").get(0).path("id").asText();
        int scheduleVersion = plan.path("data").get(0).path("version").asInt();
        String payload = "{\"scheduleId\":\"" + scheduleId + "\",\"version\":" + scheduleVersion
                + ",\"idempotencyKey\":\"idem-key-01\",\"mode\":\"OBJECTIVE\",\"answer\":\"B\",\"selfRating\":\"GOOD\"}";
        JsonNode first = body(mvc.perform(post("/api/review/submit").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isOk()).andReturn());
        JsonNode second = body(mvc.perform(post("/api/review/submit").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isOk()).andReturn());
        assertEquals(first.path("data").path("id").asText(), second.path("data").path("id").asText());
        assertTrue(second.path("data").path("replay").asBoolean());
        assertEquals(1, first.path("data").path("intervalDays").asInt());
        assertEquals(1L, attemptMapper.selectCount(Wrappers.<ReviewAttempt>lambdaQuery().eq(ReviewAttempt::getIdempotencyKey, "idem-key-01")));

        mvc.perform(post("/api/review/submit").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload.replace("idem-key-01", "idem-key-02").replace("\"version\":" + scheduleVersion, "\"version\":" + scheduleVersion)))
                .andExpect(status().isConflict());

        long before = questionMapper.selectCount(null);
        JsonNode current = body(mvc.perform(get("/api/questions/" + questionId).header("Authorization", "Bearer " + token)).andReturn());
        mvc.perform(post("/api/questions/" + questionId + "/archive").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":" + current.path("data").path("version").asInt() + "}"))
                .andExpect(status().isBadRequest());
        assertEquals(before, questionMapper.selectCount(null));
        assertEquals("CONFIRMED", body(mvc.perform(get("/api/questions/" + questionId).header("Authorization", "Bearer " + token)).andReturn()).path("data").path("status").asText());
    }

    @Test
    void objectiveSubmitWithoutAnswerIsRejectedAndBadUploadRejected() throws Exception {
        String token = token("gap_" + UUID.randomUUID().toString().substring(0, 8));
        String raw = "{\"sceneId\":\"2\",\"questionType\":\"SINGLE\",\"stem\":\"【演示数据】Choose the word.\",\"options\":[{\"key\":\"A\",\"text\":\"one\"},{\"key\":\"B\",\"text\":\"two\"}]}";
        JsonNode created = body(mvc.perform(post("/api/questions").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(raw)).andExpect(status().isOk()).andReturn());
        String id = created.path("data").path("id").asText();
        int version = created.path("data").path("version").asInt();
        mvc.perform(post("/api/questions/" + id + "/confirm").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version + "}")).andExpect(status().isOk());
        JsonNode plan = body(mvc.perform(post("/api/review/plans").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"questionIds\":[\"" + id + "\"]}")).andReturn());
        String scheduleId = plan.path("data").get(0).path("id").asText();
        mvc.perform(post("/api/review/submit").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"scheduleId\":\"" + scheduleId + "\",\"version\":1,\"idempotencyKey\":\"need-answer1\",\"mode\":\"OBJECTIVE\",\"answer\":\"A\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(multipart("/api/questions/screenshot").file("file", "not-an-image".getBytes())
                .param("sceneId", "2").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void staleVersionDoesNotOverwrite() throws Exception {
        String token = token("ver_" + UUID.randomUUID().toString().substring(0, 8));
        String id = createQuestion(token);
        String body = "{\"version\":1,\"sceneId\":\"2\",\"questionType\":\"SINGLE\",\"stem\":\"first stem stays if conflict happens later and is long enough\",\"options\":[{\"key\":\"A\",\"text\":\"one\"},{\"key\":\"B\",\"text\":\"two\"}],\"standardAnswer\":\"B\"}";
        mvc.perform(put("/api/questions/" + id).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(put("/api/questions/" + id).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body.replace("first stem", "second stem"))).andExpect(status().isConflict());
    }

    private String token(String username) throws Exception {
        JsonNode registered = body(mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"pass1234\"}")).andReturn());
        return registered.path("data").path("accessToken").asText();
    }

    private String createQuestion(String token) throws Exception {
        String raw = "{\"sceneId\":\"2\",\"questionType\":\"SINGLE\",\"stem\":\"【演示数据】The report was finished yesterday.\",\"options\":[{\"key\":\"A\",\"text\":\"finish\"},{\"key\":\"B\",\"text\":\"finished\"}],\"standardAnswer\":\"B\",\"demoMark\":true}";
        JsonNode created = body(mvc.perform(post("/api/questions").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(raw)).andExpect(status().isOk()).andReturn());
        return created.path("data").path("id").asText();
    }

    private JsonNode body(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString());
    }
}
