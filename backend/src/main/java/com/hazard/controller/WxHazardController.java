package com.hazard.controller;

import com.hazard.common.PageResult;
import com.hazard.common.Result;
import com.hazard.dto.HazardSubmitDTO;
import com.hazard.dto.RectifyDTO;
import com.hazard.dto.RecheckDTO;
import com.hazard.dto.ReviewDTO;
import com.hazard.service.AiService;
import com.hazard.service.FileService;
import com.hazard.service.HazardService;
import com.hazard.util.UserContext;
import com.hazard.vo.FollowUpVO;
import com.hazard.vo.HazardVO;
import com.hazard.vo.RecheckRecordVO;
import com.hazard.vo.ShutdownWindowVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/wx/hazard")
@RequiredArgsConstructor
public class WxHazardController {

    private final HazardService hazardService;
    private final FileService fileService;
    private final AiService aiService;

    @PostMapping("/upload-image")
    public Result<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        String url = fileService.uploadImage(file);
        Map<String, String> result = new HashMap<>();
        result.put("url", url);
        return Result.success(result);
    }

    @PostMapping("/ai-analyze")
    public Result<Map<String, Object>> aiAnalyze(@RequestParam("file") MultipartFile file) {
        Map<String, Object> analysis = aiService.analyzeImage(file);
        return Result.success(analysis);
    }

    @PostMapping("/submit")
    public Result<Long> submit(@Valid @RequestBody HazardSubmitDTO dto) {
        Long hazardId = hazardService.submit(dto);
        return Result.success(hazardId);
    }

    @GetMapping("/list")
    public Result<PageResult<HazardVO>> list(
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size) {
        Long userId = UserContext.getUserId();
        PageResult<HazardVO> page = hazardService.getUserHazards(userId, current, size, status);
        return Result.success(page);
    }

    @GetMapping("/detail/{id}")
    public Result<HazardVO> detail(@PathVariable Long id) {
        HazardVO vo = hazardService.getDetail(id);
        return Result.success(vo);
    }

    @PostMapping("/{id}/push")
    public Result<Void> push(@PathVariable Long id) {
        hazardService.push(id);
        return Result.success();
    }

    @PostMapping("/{id}/assign")
    public Result<Void> assign(@PathVariable Long id, @RequestBody Map<String, Long> body) {
        Long assigneeId = body.get("assigneeId");
        hazardService.assign(id, assigneeId);
        return Result.success();
    }

    @PostMapping("/{id}/rectify")
    public Result<Void> rectify(@PathVariable Long id, @Valid @RequestBody RectifyDTO dto) {
        hazardService.rectify(id, dto);
        return Result.success();
    }

    @PostMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @Valid @RequestBody ReviewDTO dto) {
        hazardService.review(id, dto);
        return Result.success();
    }

    @PostMapping("/{id}/recheck")
    public Result<Void> recheck(@PathVariable Long id, @Valid @RequestBody RecheckDTO dto) {
        hazardService.recheck(id, dto);
        return Result.success();
    }

    @PostMapping("/{id}/accept")
    public Result<Void> accept(@PathVariable Long id, @Valid @RequestBody ReviewDTO dto) {
        hazardService.accept(id, dto);
        return Result.success();
    }

    @GetMapping("/shutdown-windows/active")
    public Result<List<ShutdownWindowVO>> activeWindows() {
        return Result.success(hazardService.getActiveShutdownWindows());
    }

    @GetMapping("/{id}/recheck-records")
    public Result<List<RecheckRecordVO>> recheckRecords(@PathVariable Long id) {
        return Result.success(hazardService.getRecheckRecords(id));
    }

    @GetMapping("/{id}/follow-ups")
    public Result<List<FollowUpVO>> followUps(@PathVariable Long id) {
        return Result.success(hazardService.getFollowUps(id));
    }
}
