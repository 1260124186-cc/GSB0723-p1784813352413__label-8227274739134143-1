package com.hazard.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hazard.common.BusinessException;
import com.hazard.common.Constants;
import com.hazard.common.ErrorCode;
import com.hazard.common.PageResult;
import com.hazard.entity.HazardSequence;
import com.hazard.entity.ShutdownWindow;
import com.hazard.mapper.HazardSequenceMapper;
import com.hazard.mapper.ShutdownWindowMapper;
import com.hazard.service.ShutdownWindowService;
import com.hazard.vo.ShutdownWindowVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 停工窗口服务实现类
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ShutdownWindowServiceImpl implements ShutdownWindowService {

    private final ShutdownWindowMapper shutdownWindowMapper;
    private final HazardSequenceMapper hazardSequenceMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ShutdownWindow window) {
        String deviceCode = window.getDeviceCode();
        if (!Constants.ShutdownDevice.isValid(deviceCode)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "装置简称不合法，仅支持 YLQ1/YLQ2/FCT/GY");
        }

        window.setWindowNo(generateWindowNo(deviceCode));
        window.setDeviceName(Constants.ShutdownDevice.getDeviceName(deviceCode));
        if (window.getStatus() == null) {
            window.setStatus(0);
        }
        shutdownWindowMapper.insert(window);
        log.info("创建停工窗口: {}", window.getWindowNo());
        return window.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ShutdownWindow window) {
        ShutdownWindow exist = shutdownWindowMapper.selectById(window.getId());
        if (exist == null) {
            throw BusinessException.of(ErrorCode.SHUTDOWN_WINDOW_NOT_FOUND);
        }
        // 窗口编号与装置不允许改动，只更新可变字段
        exist.setStartTime(window.getStartTime());
        exist.setEndTime(window.getEndTime());
        exist.setStatus(window.getStatus());
        exist.setDescription(window.getDescription());
        shutdownWindowMapper.updateById(exist);
    }

    @Override
    public PageResult<ShutdownWindowVO> getPage(Integer page, Integer size, String deviceCode, Integer status) {
        Page<ShutdownWindow> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<ShutdownWindow> wrapper = new LambdaQueryWrapper<ShutdownWindow>()
                .eq(deviceCode != null && !deviceCode.isEmpty(), ShutdownWindow::getDeviceCode, deviceCode)
                .eq(status != null, ShutdownWindow::getStatus, status)
                .orderByDesc(ShutdownWindow::getCreateTime);
        IPage<ShutdownWindow> result = shutdownWindowMapper.selectPage(pageParam, wrapper);
        List<ShutdownWindowVO> voList = result.getRecords().stream()
                .map(this::toVO).collect(Collectors.toList());
        PageResult<ShutdownWindowVO> pr = new PageResult<>(voList, result.getTotal(),
                result.getCurrent(), result.getSize());
        return pr;
    }

    @Override
    public List<ShutdownWindowVO> getActiveList() {
        // 有效窗口：未结束(status != 2)
        List<ShutdownWindow> list = shutdownWindowMapper.selectList(
                new LambdaQueryWrapper<ShutdownWindow>()
                        .ne(ShutdownWindow::getStatus, 2)
                        .orderByDesc(ShutdownWindow::getCreateTime)
        );
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    private ShutdownWindowVO toVO(ShutdownWindow w) {
        ShutdownWindowVO vo = new ShutdownWindowVO();
        vo.setId(w.getId());
        vo.setWindowNo(w.getWindowNo());
        vo.setDeviceCode(w.getDeviceCode());
        vo.setDeviceName(w.getDeviceName());
        vo.setStartTime(w.getStartTime());
        vo.setEndTime(w.getEndTime());
        vo.setStatus(w.getStatus());
        vo.setStatusName(switch (w.getStatus() == null ? -1 : w.getStatus()) {
            case 0 -> "未开始";
            case 1 -> "进行中";
            case 2 -> "已结束";
            default -> "未知";
        });
        vo.setDescription(w.getDescription());
        vo.setCreateTime(w.getCreateTime());
        return vo;
    }

    /**
     * 生成窗口编号: JG-{deviceCode}-{yyyyMMdd}-{两位流水号}
     * 复用 t_hazard_sequence 的 date-key 序列模式，key = SW-{deviceCode}-{yyyyMMdd}
     */
    private String generateWindowNo(String deviceCode) {
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String seqKey = "SW-" + deviceCode + "-" + dateStr;

        HazardSequence sequence = hazardSequenceMapper.selectOne(
                new LambdaQueryWrapper<HazardSequence>()
                        .eq(HazardSequence::getDateKey, seqKey)
        );

        int currentSeq;
        if (sequence == null) {
            sequence = new HazardSequence();
            sequence.setDateKey(seqKey);
            sequence.setCurrentSeq(1);
            hazardSequenceMapper.insert(sequence);
            currentSeq = 1;
        } else {
            currentSeq = sequence.getCurrentSeq() + 1;
            sequence.setCurrentSeq(currentSeq);
            hazardSequenceMapper.updateById(sequence);
        }

        return String.format("JG-%s-%s-%02d", deviceCode, dateStr, currentSeq);
    }
}
