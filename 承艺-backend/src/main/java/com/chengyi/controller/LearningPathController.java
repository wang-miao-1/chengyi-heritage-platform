package com.chengyi.controller;

import com.chengyi.common.Result;
import com.chengyi.dto.LearningPathDetailVO;
import com.chengyi.dto.LearningPathNodeRequest;
import com.chengyi.dto.LearningPathRequest;
import com.chengyi.dto.LearningPathSummaryVO;
import com.chengyi.security.PublicApi;
import com.chengyi.security.UserContext;
import com.chengyi.service.LearningPathService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "学习路径")
@RestController
@RequestMapping("/learning-paths")
public class LearningPathController {
    private final LearningPathService pathService;

    public LearningPathController(LearningPathService pathService) {
        this.pathService = pathService;
    }

    @PublicApi
    @GetMapping
    public Result<List<LearningPathSummaryVO>> list() {
        return Result.ok(pathService.list());
    }

    @PublicApi
    @GetMapping("/{id}")
    public Result<LearningPathDetailVO> detail(@PathVariable Long id) {
        return Result.ok(pathService.detail(id, UserContext.get()));
    }

    @PostMapping
    public Result<LearningPathSummaryVO> create(@Valid @RequestBody LearningPathRequest request) {
        return Result.ok(pathService.createPath(request, UserContext.require()));
    }

    @PostMapping("/{pathId}/nodes")
    public Result<LearningPathDetailVO> addNode(@PathVariable Long pathId,
                                                @Valid @RequestBody LearningPathNodeRequest request) {
        return Result.ok(pathService.addNode(pathId, request, UserContext.require()));
    }

    @PutMapping("/{pathId}/nodes/{nodeId}")
    public Result<LearningPathDetailVO> updateNode(@PathVariable Long pathId, @PathVariable Long nodeId,
                                                   @Valid @RequestBody LearningPathNodeRequest request) {
        return Result.ok(pathService.updateNode(pathId, nodeId, request, UserContext.require()));
    }

    @DeleteMapping("/{pathId}/nodes/{nodeId}")
    public Result<Void> deleteNode(@PathVariable Long pathId, @PathVariable Long nodeId) {
        pathService.deleteNode(pathId, nodeId, UserContext.require());
        return Result.ok();
    }
}
