package org.example.api.unittest.controller;

import org.example.api.controller.TutorialController;
import org.example.api.exception.GlobalExceptionHandler;
import org.example.api.model.Tutorial;
import org.example.api.service.TutorialService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Standalone MockMvc 테스트 - Spring Boot ApplicationContext 없이 컨트롤러만 로드.
 */
@ExtendWith(MockitoExtension.class)
public class TutorialControllerTest {

    private static final String BASE_PATH = "/example/tutorial/api/v1/tutorials";

    MockMvc mvc;

    @Mock
    TutorialService mockService;

    @InjectMocks
    TutorialController tutorialController;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(tutorialController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("튜토리얼 전체 조회 - JSend 포맷으로 data 배열 반환")
    public void getAllTutorialsTest() throws Exception {
        String title = "test";
        String description = "test description";

        List<Tutorial> tutorials = new ArrayList<>();
        tutorials.add(Tutorial.builder().title(title).description(description).published(false).build());
        given(mockService.findAll()).willReturn(tutorials);

        mvc.perform(get(BASE_PATH).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("OK"))
                .andExpect(jsonPath("$.data[0].title").value(title))
                .andExpect(jsonPath("$.data[0].description").value(description))
                .andDo(print());
    }

    @Test
    @DisplayName("튜토리얼 전체 조회 - 결과 없음일 때 200 + 빈 배열")
    public void getAllTutorialsTest_Empty() throws Exception {
        given(mockService.findAll()).willReturn(Collections.emptyList());

        mvc.perform(get(BASE_PATH).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    @DisplayName("id별 튜토리얼 조회 - JSend 포맷으로 data 객체 반환")
    public void getTutorialByIdTest() throws Exception {
        int id = 5;
        String title = "abc";
        String description = "abc description";

        Tutorial tutorial = Tutorial.builder().id(id).title(title).description(description).published(false).build();
        given(mockService.findById(id)).willReturn(tutorial);

        mvc.perform(get(BASE_PATH + "/" + id).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.title").value(title))
                .andExpect(jsonPath("$.data.description").value(description))
                .andDo(print());
    }

    @Test
    @DisplayName("id별 튜토리얼 조회 - 존재하지 않을 때 404 + JSend 에러 포맷")
    public void getTutorialByIdTest_NotFound() throws Exception {
        int id = 999;
        given(mockService.findById(id)).willReturn(null);

        mvc.perform(get(BASE_PATH + "/" + id).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }
}
