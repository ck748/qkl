package com.ggbond.defectdetection.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ggbond.defectdetection.pojo.DetectImageHash;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检测图片哈希存证记录 Mapper
 */
@Mapper
public interface DetectImageHashMapper extends BaseMapper<DetectImageHash> {
}
