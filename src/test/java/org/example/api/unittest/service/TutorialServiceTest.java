package org.example.api.unittest.service;

import org.example.api.model.Tutorial;
import org.example.api.service.TutorialService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
public class TutorialServiceTest {

    @Mock
    TutorialService tutorialService;

    @Test
    @DisplayName("튜토리얼 생성 시 save가 올바른 인자로 한 번 호출되는지 확인")
    public void createTutorialTest() {
        String title = "test";
        String description = "test description";

        Tutorial tutorial = Tutorial.builder().title(title).description(description).published(false).build();

        tutorialService.save(tutorial);

        verify(tutorialService, times(1)).save(argThat(t ->
                title.equals(t.getTitle()) && description.equals(t.getDescription()) && !t.isPublished()));
    }
}
