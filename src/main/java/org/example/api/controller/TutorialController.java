package org.example.api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.api.docs.CommonApiErrorResponses;
import org.example.api.docs.ErrorApiResponse;
import org.example.api.docs.TutorialApiResponse;
import org.example.api.docs.TutorialListApiResponse;
import org.example.api.dto.CreateTutorialRequest;
import org.example.api.dto.TutorialResponse;
import org.example.api.dto.UpdateTutorialRequest;
import org.example.api.exception.NotFoundException;
import org.example.api.model.Tutorial;
import org.example.api.service.TutorialService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "tutorial", description = "튜토리얼 컨텐츠 등록·조회·수정·삭제 API")
@RestController
@RequestMapping(value = "/example/tutorial/api/v1/tutorials",
        produces = MediaType.APPLICATION_JSON_VALUE)
@CommonApiErrorResponses
public class TutorialController {

    private final TutorialService tutorialService;

    public TutorialController(TutorialService tutorialService) {
        this.tutorialService = tutorialService;
    }

    @Operation(
            operationId = "getAllTutorials",
            summary = "튜토리얼 목록 조회",
            description = "등록된 튜토리얼을 조회한다. title이 주어지면 제목에 해당 문자열이 포함된 항목만 반환하며, 결과가 없을 경우 빈 배열을 반환한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK",
                    content = @Content(schema = @Schema(implementation = TutorialListApiResponse.class)))
    })
    @GetMapping
    public ResponseEntity<org.example.api.dto.ApiResponse<List<TutorialResponse>>> getAllTutorials(
            @Parameter(description = "제목 검색어. 포함된 문자열로 필터링한다.", example = "Spring")
            @RequestParam(required = false) String title) {

        List<Tutorial> tutorials = (title == null)
                ? tutorialService.findAll()
                : tutorialService.findByTitleContaining(title);

        List<TutorialResponse> body = tutorials.stream().map(TutorialResponse::from).toList();
        return ResponseEntity.ok(org.example.api.dto.ApiResponse.ok(body));
    }

    @Operation(
            operationId = "getTutorialById",
            summary = "튜토리얼 단건 조회",
            description = "id로 튜토리얼 단건을 조회한다. 존재하지 않으면 404를 반환한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK",
                    content = @Content(schema = @Schema(implementation = TutorialApiResponse.class))),
            @ApiResponse(responseCode = "404", description = "Not Found",
                    content = @Content(schema = @Schema(implementation = ErrorApiResponse.class)))
    })
    @GetMapping("/{id}")
    public ResponseEntity<org.example.api.dto.ApiResponse<TutorialResponse>> getTutorialById(
            @Parameter(description = "조회할 튜토리얼의 ID", required = true, example = "1")
            @PathVariable int id) {

        Tutorial tutorial = tutorialService.findById(id);
        if (tutorial == null) {
            throw new NotFoundException("tutorial not found: " + id);
        }
        return ResponseEntity.ok(org.example.api.dto.ApiResponse.ok(TutorialResponse.from(tutorial)));
    }

    @Operation(
            operationId = "createTutorial",
            summary = "튜토리얼 생성",
            description = "신규 튜토리얼을 생성한다. published 미지정 시 false로 저장된다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created",
                    content = @Content(schema = @Schema(implementation = TutorialApiResponse.class)))
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<org.example.api.dto.ApiResponse<TutorialResponse>> createTutorial(
            @RequestBody @Valid CreateTutorialRequest request) {

        Tutorial saved = tutorialService.save(new Tutorial(
                request.title(),
                request.description(),
                Boolean.TRUE.equals(request.published())));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(org.example.api.dto.ApiResponse.created(TutorialResponse.from(saved)));
    }

    @Operation(
            operationId = "updateTutorial",
            summary = "튜토리얼 수정",
            description = "id에 해당하는 튜토리얼을 수정한다. 일부 필드만 변경해도 전체 컨텐츠를 반환한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK",
                    content = @Content(schema = @Schema(implementation = TutorialApiResponse.class))),
            @ApiResponse(responseCode = "404", description = "Not Found",
                    content = @Content(schema = @Schema(implementation = ErrorApiResponse.class)))
    })
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<org.example.api.dto.ApiResponse<TutorialResponse>> updateTutorial(
            @Parameter(description = "수정할 튜토리얼의 ID", required = true, example = "1")
            @PathVariable int id,
            @RequestBody @Valid UpdateTutorialRequest request) {

        Tutorial tutorial = tutorialService.findById(id);
        if (tutorial == null) {
            throw new NotFoundException("tutorial not found: " + id);
        }
        tutorial.setTitle(request.title());
        tutorial.setDescription(request.description());
        tutorial.setPublished(Boolean.TRUE.equals(request.published()));

        Tutorial updated = tutorialService.save(tutorial);
        return ResponseEntity.ok(org.example.api.dto.ApiResponse.ok(TutorialResponse.from(updated)));
    }

    @Operation(
            operationId = "deleteTutorial",
            summary = "튜토리얼 삭제",
            description = "id에 해당하는 튜토리얼을 삭제한다. 성공 시 본문 없이 204를 반환한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "No Content")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTutorial(
            @Parameter(description = "삭제할 튜토리얼의 ID", required = true, example = "1")
            @PathVariable int id) {
        tutorialService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
