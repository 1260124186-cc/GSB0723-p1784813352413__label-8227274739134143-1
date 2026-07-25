package com.hazard.controller;

import com.hazard.common.PageResult;
import com.hazard.common.Result;
import com.hazard.dto.HazardSubmitDTO;
import com.hazard.dto.RecheckDTO;
import com.hazard.dto.RectifyDTO;
import com.hazard.dto.ReviewDTO;
import com.hazard.service.AiService;
import com.hazard.service.FileService;
import com.hazard.service.HazardService;
import com.hazard.service.ShutdownWindowService;
import com.hazard.util.UserContext;
import com.hazard.vo.HazardVO;
import com.hazard.vo.ShutdownWindowVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 微信小程序隐患控制器
 * 处理隐患上报、查看、处理等接口
 */
@Slf4j
@RestController
@RequestMapping("/api/wx/hazard")
@RequiredArgsConstructor
public class WxHazardController {

    private final HazardService hazardService;
    private final FileService fileService;
    private final AiService aiService;
    private final ShutdownWindowService shutdownWindowService;

    /**
     * 上传图片
     *
     * @param file 图片文件
     * @return 图片URL
     */
    @PostMapping("/upload-image")
    public Result<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        String url = fileService.uploadImage(file);
        Map<String, String> result = new HashMap<>();
        result.put("url", url);
        return Result.success(result);
    }

    /**
     * AI分析图片
     * 调用AI接口分析图片中的安全隐患
     *
     * @param file 图片文件
     * @return AI分析结果
     */
    @PostMapping("/ai-analyze")
    public Result<Map<String, Object>> aiAnalyze(@RequestParam("file") MultipartFile file) {
        Map<String, Object> analysis = aiService.analyzeImage(file);
        return Result.success(analysis);
    }

    /**
     * 提交隐患
     *
     * @param dto 隐患信息
     * @return 隐患ID
     */
    @PostMapping("/submit")
    public Result<Long> submit(@Valid @RequestBody HazardSubmitDTO dto) {
        Long hazardId = hazardService.submit(dto);
        return Result.success(hazardId);
    }

    /**
     * 获取我的隐患列表
     * 包括我上报的、需要我处理的
     *
     * @param status 状态筛选(可选)
     * @param current 当前页
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping("/list")
    public Result<PageResult<HazardVO>> list(
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size) {
        Long userId = UserContext.getUserId();
        PageResult<HazardVO> page = hazardService.getUserHazards(userId, current, size, status);
        return Result.success(page);
    }

    /**
     * 获取隐患详情
     *
     * @param id 隐患ID
     * @return 隐患详情
     */
    @GetMapping("/detail/{id}")
    public Result<HazardVO> detail(@PathVariable Long id) {
        HazardVO vo = hazardService.getDetail(id);
        return Result.success(vo);
    }

    /**
     * 推送隐患到下一级
     *
     * @param id 隐患ID
     * @return 操作结果
     */
    @PostMapping("/{id}/push")
    public Result<Void> push(@PathVariable Long id) {
        hazardService.push(id);
        return Result.success();
    }

    /**
     * 指派整改人
     *
     * @param id 隐患ID
     * @param assigneeId 整改人ID
     * @return 操作结果
     */
    @PostMapping("/{id}/assign")
    public Result<Void> assign(@PathVariable Long id, @RequestBody Map<String, Long> body) {
        Long assigneeId = body.get("assigneeId");
        hazardService.assign(id, assigneeId);
        return Result.success();
    }

    /**
     * 提交整改
     *
     * @param id 隐患ID
     * @param dto 整改信息
     * @return 操作结果
     */
    @PostMapping("/{id}/rectify")
    public Result<Void> rectify(@PathVariable Long id, @Valid @RequestBody RectifyDTO dto) {
        hazardService.rectify(id, dto);
        return Result.success();
    }

    /**
     * 复查
     *
     * @param id 隐患ID
     * @param dto 复查信息
     * @return 操作结果
     */
    @PostMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @Valid @RequestBody ReviewDTO dto) {
        hazardService.review(id, dto);
        return Result.success();
    }

    /**
     * 验收
     *
     * @param id 隐患ID
     * @param dto 验收信息
     * @return 操作结果
     */
    @PostMapping("/{id}/accept")
    public Result<Void> accept(@PathVariable Long id, @Valid @RequestBody ReviewDTO dto) {
        hazardService.accept(id, dto);
        return Result.success();
    }

    /**
     * 复核(停工窗口高风险隐患整改后，班组长及以上可操作)
     *
     * @param id 隐患ID
     * @param dto 复核信息
     * @return 操作结果
     */
    @PostMapping("/{id}/recheck")
    public Result<Void> recheck(@PathVariable Long id, @Valid @RequestBody RecheckDTO dto) {
        hazardService.recheck(id, dto);
        return Result.success();
    }

    /**
     * 获取有效停工窗口列表(小程序提报选用)
     *
     * @return 停工窗口列表
     */
    @GetMapping("/shutdown-window/list")
    public Result<List<ShutdownWindowVO>> shutdownWindows() {
        return Result.success(shutdownWindowService.getActiveList());
    }
}
