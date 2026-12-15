package com.ggbond.defectdetection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ggbond.defectdetection.pojo.CameraWatchRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 相机抓拍与 AI 检测记录 Mapper
 */
@Mapper
public interface CameraWatchRecordMapper extends BaseMapper<CameraWatchRecord> {
}
