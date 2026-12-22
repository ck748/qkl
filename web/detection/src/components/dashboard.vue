<!-- 实时检测 -->
<template>
  <div class="monitoring-dashboard">
    <!-- 顶部标题区域 -->
    <div class="dashboard-header">
      <h2 class="title">检测图像</h2>
      <el-button 
        @click="Refresh" 
        type="primary" 
        icon="el-icon-refresh" 
        size="small"
        class="refresh-btn"
      >
        刷新数据
      </el-button>
    </div>

    <!-- 主要内容区域 -->
    <div class="main-content">
      <el-row :gutter="20">
        <!-- 左侧：待检工件原图集（28张 4×7） -->
        <el-col :span="12">
          <el-card class="monitoring-card gallery-card" shadow="hover">
            <div slot="header" class="card-header gallery-header">
              <div class="header-left-title">
                <i class="el-icon-picture-outline-round header-icon text-blue"></i>
                <span class="header-main-title">待检工件原图集</span>
              </div>
              <div class="header-right-meta">
                <span class="gallery-status-dot blue"></span>
                <span class="gallery-meta-text">待视觉巡检</span>
              </div>
            </div>
            <div class="gallery-grid-container custom-scrollbar">
              <div class="industrial-image-grid" v-if="pendingImageList.length > 0">
                <div
                  v-for="(item, idx) in pendingImageList"
                  :key="item.id || idx"
                  class="grid-img-cell"
                  @click="handlePreviewImage(item, 'pending', idx)"
                >
                  <div class="img-thumb-box">
                    <img
                      :src="getImageUrl(item.imagePath)"
                      class="thumb-img"
                      loading="lazy"
                      @error="handleImgError"
                    />
                    <span class="cell-index-badge font-mono">#{{ String(idx + 1).padStart(2, '0') }}</span>
                    <div class="cell-hover-mask">
                      <i class="el-icon-zoom-in"></i>
                    </div>
                  </div>
                  <div class="cell-meta-bar">
                    <span class="cell-filename" :title="item.imageName || ('待检工件-' + (idx + 1))">
                      {{ item.imageName || ('待检工件-' + (idx + 1)) }}
                    </span>
                  </div>
                </div>
              </div>
              <div v-else class="no-image-gallery">
                <i class="el-icon-picture-outline no-image-icon"></i>
                <p>暂无待检工件图片</p>
              </div>
            </div>
          </el-card>
        </el-col>

        <!-- 右侧：已检缺陷工件图谱 -->
        <el-col :span="12">
          <el-card class="defect-card gallery-card" shadow="hover">
            <div slot="header" class="card-header gallery-header">
              <div class="header-left-title">
                <i class="el-icon-warning-outline header-icon text-danger"></i>
                <span class="header-main-title">已检缺陷图片</span>
              </div>
              <div class="header-right-meta">
                <span class="gallery-status-dot red"></span>
                <span class="gallery-meta-text">缺陷精准标记</span>
                <el-button
                  type="danger"
                  size="mini"
                  plain
                  icon="el-icon-delete"
                  :loading="clearingImages"
                  @click="handleClearDetectedImages"
                >清空图片</el-button>
              </div>
            </div>
            <div class="gallery-grid-container custom-scrollbar">
              <div class="industrial-image-grid" v-if="defectImageList.length > 0">
                <div
                  v-for="(item, idx) in defectImageList"
                  :key="item.id || idx"
                  class="grid-img-cell defect-cell"
                  :class="getDefectCardBorderClass(item)"
                  @click="handlePreviewImage(item, 'detected', idx)"
                >
                  <div class="img-thumb-box">
                    <img
                      :src="getBase64ImageUrl(item.imgBase64)"
                      class="thumb-img"
                      loading="lazy"
                    />
                    <span class="cell-index-badge font-mono">#{{ String(idx + 1).padStart(2, '0') }}</span>
                    <div class="cell-hover-mask">
                      <i class="el-icon-zoom-in"></i>
                    </div>
                  </div>
                  <div class="cell-meta-bar">
                    <span class="cell-filename" :title="item.workOrderId || ('工单-' + (idx + 1))">
                      {{ item.workOrderId || (item.time ? formatTimeShort(item.time) : '工单-' + (idx + 1)) }}
                    </span>
                  </div>
                </div>
              </div>
              <div v-else class="no-image-gallery">
                <i class="el-icon-warning-outline no-image-icon"></i>
                <p>暂无已检缺陷工件记录</p>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>

      <!-- 底部统计信息 & AI智能工艺研判 -->
      <div class="stats-section">
        <el-card class="stats-card" shadow="hover">
          <div slot="header" class="card-header stats-header-container">
            <div class="stats-header-left" style="display: flex; align-items: center; gap: 8px;">
              <i class="el-icon-data-analysis header-icon" style="color: #409EFF; font-size: 16px;"></i>
              <span class="stats-header-title" style="font-weight: 600; color: #303133; font-size: 16px;">统计信息</span>
            </div>
            <div class="chain-head-right">
              <div class="chain-metric">
                <span class="chain-metric-label">私有链块高</span>
                <span class="chain-metric-value chain-mono" :class="{ 'is-rising': blockHeightFlash }">#{{ chainBlockNumber === null ? '--' : chainBlockNumber }}</span>
              </div>
              <div class="chain-metric">
                <span class="chain-metric-label">已上链</span>
                <span class="chain-metric-value chain-mono">{{ onChainCount }}</span>
              </div>
              <div class="chain-metric">
                <span class="chain-metric-label">待人工复核</span>
                <span class="chain-metric-value chain-mono">{{ pendingReviewCount }}</span>
              </div>
              <div class="chain-metric">
                <span class="chain-metric-label">联盟链已同步</span>
                <span class="chain-metric-value chain-mono">{{ consortiumSyncedCount }}</span>
              </div>
            </div>
          </div>

          <!-- 缺陷存证上链（私有链）：编号 + 缺陷类别 + 缺陷图片 打包为一个区块 -->
          <div class="chain-panel">
            <div class="chain-panel-head">
              <div class="chain-head-left">
                <i class="el-icon-connection chain-head-icon"></i>
                <span class="chain-head-title">缺陷存证上链</span>
                <span class="chain-head-sub">私有链全量存证 · 合格件编号 + 质检信息同步联盟链</span>
              </div>
              <el-switch v-model="autoStoreEnabled" active-text="无缺陷件自动上链" class="chain-switch"></el-switch>
            </div>
            <el-table
              :data="chainRecords"
              height="260"
              class="chain-table"
              empty-text="暂无存证记录，等待图片采集"
            >
              <el-table-column prop="workpieceNo" label="半轴编号" width="140">
                <template slot-scope="scope">
                  <span class="chain-no chain-mono">{{ scope.row.workpieceNo }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="defectCategory" label="缺陷类别" min-width="120" show-overflow-tooltip>
                <template slot-scope="scope">
                  <span class="chain-category">{{ scope.row.defectCategory || '-' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="缺陷图片" width="84" align="center">
                <template slot-scope="scope">
                  <img :src="scope.row.imageUrl" class="chain-thumb" @error="handleImgError" />
                </template>
              </el-table-column>
              <el-table-column label="来源" width="92" align="center">
                <template slot-scope="scope">
                  <el-tag size="mini" :type="scope.row.source === 'detected' ? 'danger' : 'info'" effect="plain">
                    {{ scope.row.source === 'detected' ? '缺陷检出' : '采集原图' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="是否完成人工复核" width="132" align="center">
                <template slot-scope="scope">
                  <span v-if="scope.row.source !== 'detected'" class="state-flag is-auto">无需复核</span>
                  <span v-else-if="scope.row.reviewed" class="state-flag is-done">人工复核已完成</span>
                  <span v-else class="state-flag is-wait">待人工复核</span>
                </template>
              </el-table-column>
              <el-table-column label="是否上链" width="96" align="center">
                <template slot-scope="scope">
                  <span v-if="scope.row.onChain" class="state-flag is-on">已上链</span>
                  <span v-else class="state-flag is-off">未上链</span>
                </template>
              </el-table-column>
              <el-table-column label="联盟链" width="140" align="center">
                <template slot-scope="scope">
                  <span v-if="!isQualifiedRecord(scope.row)" class="state-flag is-auto">不适用</span>
                  <span v-else-if="!scope.row.onChain" class="state-flag is-off">待上私有链</span>
                  <span v-else-if="scope.row.consortiumSynced" class="chain-height chain-mono">已同步 #{{ formatBlockHeight(scope.row.consortiumBlockNumber) }}</span>
                  <el-button
                    v-else
                    size="mini"
                    type="primary"
                    plain
                    icon="el-icon-share"
                    :loading="syncingKeys.includes(scope.row.key)"
                    @click="handleConsortiumSync(scope.row)"
                  >{{ scope.row.consortiumError ? '重试同步' : '同步到联盟链' }}</el-button>
                </template>
              </el-table-column>
              <el-table-column label="区块高度" width="104" align="center">
                <template slot-scope="scope">
                  <span v-if="scope.row.onChain" class="chain-height chain-mono">#{{ formatBlockHeight(scope.row.blockNumber) }}</span>
                  <span v-else class="empty-text">-</span>
                </template>
              </el-table-column>
              <el-table-column label="交易哈希" min-width="120" show-overflow-tooltip>
                <template slot-scope="scope">
                  <span v-if="scope.row.txHash" class="chain-tx chain-mono">{{ scope.row.txHash }}</span>
                  <span v-else class="empty-text">-</span>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="180" align="center">
                <template slot-scope="scope">
                  <el-button
                    v-if="scope.row.source === 'detected' && !scope.row.reviewed"
                    size="mini"
                    type="warning"
                    plain
                    icon="el-icon-s-check"
                    :loading="reviewingKeys.includes(scope.row.key)"
                    @click="handleReview(scope.row)"
                  >完成人工复核</el-button>
                  <el-button
                    v-else-if="scope.row.source === 'detected' && !scope.row.onChain"
                    size="mini"
                    type="primary"
                    icon="el-icon-upload2"
                    :loading="storingKeys.includes(scope.row.key)"
                    @click="handleStore(scope.row)"
                  >点击上链</el-button>
                  <el-button
                    v-else-if="!scope.row.onChain && isQualifiedRecord(scope.row)"
                    size="mini"
                    type="primary"
                    plain
                    icon="el-icon-upload2"
                    :loading="storingKeys.includes(scope.row.key)"
                    @click="handleStore(scope.row)"
                  >直接上链</el-button>
                  <el-button
                    v-else-if="!scope.row.onChain"
                    size="mini"
                    type="info"
                    plain
                    disabled
                  >需先检测</el-button>
                  <span v-else class="chain-done"><i class="el-icon-circle-check"></i> 已打包上链</span>
                </template>
              </el-table-column>
            </el-table>
          </div>

        </el-card>
      </div>
    </div>

    <!-- AI智控专家分析报告弹窗（支持打印 / 导出PDF） -->
    <el-dialog
      :visible.sync="expertReportVisible"
      title="汽车半轴表面缺陷检测工艺处置单"
      width="85%"
      class="expert-report-dialog"
      top="4vh"
      :close-on-click-modal="false"
      :lock-scroll="false"
      append-to-body
    >
      <div class="dialog-actions no-print" style="text-align: right; margin-bottom: 10px;">
        <el-button type="primary" size="small" icon="el-icon-printer" @click="printExpertReport">
          打印 / 导出 PDF 检测单
        </el-button>
      </div>

      <div v-if="expertReportLoading" class="expert-loading">
        <i class="el-icon-loading"></i>
        <p>正在生成工业标准检测单...</p>
      </div>
      <div v-else-if="currentExpertReport" class="expert-report-container" id="expert-report-printable">
        <div class="industrial-report-paper">
          <!-- 标题区 -->
          <div class="industrial-header">
            <div class="header-logo">灵眸巡诊</div>
            <h1 class="header-title">汽车半轴表面缺陷检测工艺处置单</h1>
            <div class="header-code">报告编号: {{ currentExpertReport.id || '-' }}</div>
          </div>

          <!-- 基础信息表格 -->
          <table class="industrial-meta-table">
            <tr>
              <td class="meta-label">检测单号</td><td class="meta-value">{{ currentExpertReport.id || '-' }}</td>
              <td class="meta-label">检测时间</td><td class="meta-value">{{ currentExpertReport.time || '-' }}</td>
              <td class="meta-label">检测耗时</td><td class="meta-value">{{ currentExpertReport.runtime || 0 }} s</td>
            </tr>
            <tr>
              <td class="meta-label">算法版本</td><td class="meta-value">Expert-Model v2.4</td>
              <td class="meta-label">采集数量</td><td class="meta-value">{{ currentExpertReport.actualImages || 0 }} / {{ currentExpertReport.expectedImages || 0 }}</td>
              <td class="meta-label">端点检测</td>
              <td class="meta-value font-bold" :class="currentExpertReport.endpointNormalCount === currentExpertReport.endpointNormalRequired ? 'text-ok' : 'text-ng'">
                {{ currentExpertReport.endpointNormalCount || 0 }} / {{ currentExpertReport.endpointNormalRequired || 0 }}
                <span v-if="currentExpertReport.endpointNormalCount !== currentExpertReport.endpointNormalRequired" style="font-size:12px; margin-left:5px;">(不完整)</span>
              </td>
            </tr>
          </table>

          <!-- 核心结论区 -->
          <div class="industrial-section">
            <div class="section-title">一、 检测结论</div>
            <div class="industrial-kpi-row">
              <div class="kpi-item">
                <div class="kpi-title">缺陷总数</div>
                <div class="kpi-value" :class="currentExpertReport.defectionsSum > 0 ? 'text-ng' : 'text-ok'">{{ currentExpertReport.defectionsSum || 0 }} <span style="font-size:14px; font-weight:normal;">处</span></div>
              </div>
              <div class="kpi-item">
                <div class="kpi-title">风险等级</div>
                <div class="kpi-value">{{ currentExpertAdvice && currentExpertAdvice['最严重等级'] ? currentExpertAdvice['最严重等级'] : '-' }}</div>
              </div>
              <div class="kpi-item">
                <div class="kpi-title">缺陷占比</div>
                <div class="kpi-value">{{ currentExpertReport.actualImages > 0 ? ((expertDefectImagesCount / currentExpertReport.actualImages) * 100).toFixed(1) : 0 }}%</div>
              </div>
              <div class="kpi-item">
                <div class="kpi-title">采集可信度</div>
                <div class="kpi-value" :class="currentExpertReport.trustedCollection ? 'text-ok' : 'text-ng'">{{ currentExpertReport.trustedCollection ? '高' : '异常' }}</div>
              </div>
              <div class="kpi-item">
                <div class="kpi-title">最终判定</div>
                <div class="kpi-value text-action">{{ currentExpertAdvice && (currentExpertAdvice['最终判定'] || currentExpertAdvice['最终处置建议']) ? (currentExpertAdvice['最终判定'] || currentExpertAdvice['最终处置建议']) : '-' }}</div>
              </div>
            </div>
          </div>

          <!-- 图像与AI分析 -->
          <div class="industrial-section split-section">
            <div class="split-left">
              <div class="section-title">二、 缺陷视觉图谱</div>
              <div style="display: flex; gap: 35px;">
                <!-- 左侧：缺陷照片 (展示2张，撑满高度) -->
                <div style="flex: 1; display: flex; flex-direction: column;">
                  <div style="text-align: center; font-size: 24px; font-weight: bold; margin-bottom: 15px;">缺陷照片 ({{ sliceImagesList.length }}张)</div>
                  <div class="img-frame" style="align-items: center; justify-content: center; padding: 15px; flex: 1; height: 320px;">
                    <div style="display: grid; grid-template-columns: repeat(2, 1fr); grid-template-rows: repeat(2, 1fr); gap: 15px; width: 100%; height: 100%;">
                      <div v-for="(img, idx) in currentSliceImagesPage" :key="'defect-'+idx" style="border: 2px solid #ccc; background: #fff; overflow: hidden; display: flex; justify-content: center; align-items: center; width: 100%; height: 100%;">
                        <img :src="getBase64ImageUrl(img)" style="max-width: 100%; max-height: 100%; object-fit: contain;" />
                      </div>
                    </div>
                  </div>
                  <div class="img-ctrl no-print" style="visibility: hidden;">
                     <span class="page-text">当前页: 1 / 1</span>
                     <div>
                       <el-button size="mini" disabled>上一页</el-button>
                       <el-button size="mini" disabled>下一页</el-button>
                     </div>
                  </div>
                </div>
                <!-- 右侧：正常照片 (每次展示4张，支持翻页) -->
                <div style="flex: 1; display: flex; flex-direction: column;">
                  <div style="text-align: center; font-size: 24px; font-weight: bold; margin-bottom: 15px;">正常照片 ({{ normalImagesList.length }}张)</div>
                  <div class="img-frame" style="align-items: center; justify-content: center; padding: 15px; flex: 1; height: 320px;">
                    <div style="display: grid; grid-template-columns: repeat(2, 1fr); grid-template-rows: repeat(2, 1fr); gap: 15px; width: 90%; height: 90%;">
                      <div v-for="(img, idx) in currentNormalImagesPage" :key="'normal-'+idx" style="border: 2px solid #ccc; background: #fff; overflow: hidden; display: flex; justify-content: center; align-items: center; width: 100%; height: 100%;">
                        <img :src="getBase64ImageUrl(img)" style="max-width: 100%; max-height: 100%; object-fit: contain;" />
                      </div>
                    </div>
                  </div>
                  <div class="img-ctrl no-print">
                     <span class="page-text">当前页: {{ currentNormalIndex + 1 }} / {{ totalNormalPages || 1 }}</span>
                     <div>
                       <el-button size="mini" @click="prevNormalImage" :disabled="currentNormalIndex <= 0">上一页</el-button>
                       <el-button size="mini" @click="nextNormalImage" :disabled="currentNormalIndex >= totalNormalPages - 1">下一页</el-button>
                     </div>
                  </div>
                </div>
              </div>
            </div>
            <div class="split-right">
              <div class="section-title">三、 AI 研判报告</div>
              <table class="industrial-ai-table">
                <tr>
                  <th width="30%">总体缺陷情况</th>
                  <td>{{ currentExpertAdvice && currentExpertAdvice['总体缺陷情况'] ? currentExpertAdvice['总体缺陷情况'] : '-' }}</td>
                </tr>
                <tr>
                  <th>综合分析依据</th>
                  <td>{{ currentExpertAdvice && currentExpertAdvice['综合分析依据'] ? currentExpertAdvice['综合分析依据'] : '-' }}</td>
                </tr>
                <tr>
                  <th>车间处置指令</th>
                  <td class="text-action font-bold">{{ currentExpertAdvice && (currentExpertAdvice['车间处置指令'] || currentExpertAdvice['最终处置建议']) ? (currentExpertAdvice['车间处置指令'] || currentExpertAdvice['最终处置建议']) : '-' }}</td>
                </tr>
              </table>
            </div>
          </div>

          <!-- 缺陷明细表 -->
          <div class="industrial-section">
            <div class="section-title">四、 缺陷明细记录</div>
            <table class="industrial-detail-table">
              <thead>
                <tr>
                  <th width="60">序号</th>
                  <th width="150">所属原图</th>
                  <th width="120">缺陷类型</th>
                  <th width="100">本图缺陷数</th>
                  <th width="100">判定状态</th>
                  <th>初步工艺建议</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(row, index) in expertTableList" :key="index">
                  <td align="center">{{ index + 1 }}</td>
                  <td align="center">{{ row.imageName || '-' }}</td>
                  <td align="center">{{ row.category || '-' }}</td>
                  <td align="center">{{ row.defectCount || 0 }}</td>
                  <td align="center" :class="row.status === 'NG' ? 'text-ng' : ''">{{ row.status || '-' }}</td>
                  <td>{{ row.repairSuggestion || '-' }}</td>
                </tr>
                <tr v-if="!expertTableList || expertTableList.length === 0">
                  <td colspan="6" align="center" style="padding: 20px; color: #999;">暂无缺陷明细记录</td>
                </tr>
              </tbody>
            </table>
          </div>

          <!-- 签字栏 -->
          <div class="industrial-footer">
            <div class="sign-block">审核人签字：<span class="line" style="text-align: center;">{{ currentLoginUser || 'admin' }}</span></div>
            <div class="sign-block">日期：<span class="line" style="text-align: center; font-size: 13px;">{{ currentPrintDate || '-' }}</span></div>
          </div>
          <div class="industrial-remark">
            * 备注：本报告由灵眸巡诊视觉模型自动生成，仅供生产线质检与工艺处置复核参考，不可替代最终人工确认。
          </div>
        </div>
      </div>
    </el-dialog>

    <!-- 工件图片高清放大检视弹窗 -->
    <el-dialog
      :visible.sync="previewDialogVisible"
      :title="previewTitle"
      :width="previewType === 'detected' ? '1180px' : '720px'"
      custom-class="preview-gallery-dialog"
      :lock-scroll="false"
      append-to-body
    >
      <div class="preview-modal-body" v-if="previewItem" :class="{'dual-pane': previewType === 'detected'}">
        <!-- 左栏：高清原图/切片图与工件信息 -->
        <div class="preview-left-pane">
          <div class="preview-img-box">
            <img
              :src="previewType === 'pending' ? getImageUrl(previewItem.imagePath) : getBase64ImageUrl(previewItem.imgBase64)"
              class="preview-enlarged-img"
              alt="工件图"
            />
          </div>
          <div class="preview-info-panel">
            <div class="preview-info-row">
              <span class="p-label">工件标识:</span>
              <span class="p-value font-mono">{{ previewItem.imageName || previewItem.workOrderId || ('工件编号 #' + (previewIndex + 1)) }}</span>
            </div>
            <div class="preview-info-row" v-if="previewType === 'detected'">
              <span class="p-label">检测时间:</span>
              <span class="p-value">{{ previewItem.time || '-' }}</span>
            </div>
            <div class="preview-info-row" v-if="previewType === 'detected'">
              <span class="p-label">缺陷总数:</span>
              <span class="p-value">
                <el-tag size="small" :type="(previewItem.defectionsSum > 0 || (previewItem.defections && previewItem.defections.length > 0)) ? 'danger' : 'success'">
                  {{ (previewItem.defections && previewItem.defections.length > 0) ? previewItem.defections.length : (previewItem.defectionsSum || 0) }} 处缺陷
                </el-tag>
              </span>
            </div>
          </div>
        </div>

        <!-- 右栏：完整缺陷信息明细表（还原大屏右侧缺陷卡完整维度） -->
        <div class="preview-right-pane" v-if="previewType === 'detected'" v-loading="previewLoading">
          <div class="defect-pane-header">
            <div class="pane-title-wrap">
              <i class="el-icon-warning-outline pane-icon text-danger"></i>
              <span class="pane-title-text">缺陷详细信息</span>
              <el-badge
                :value="(previewItem.defections || []).length || previewItem.defectionsSum || 0"
                class="pane-defect-badge"
                type="danger"
              ></el-badge>
            </div>
            <span class="pane-subtitle font-mono">工件缺陷切片深度特征</span>
          </div>

          <div class="defect-table-wrapper">
            <el-table
              :data="previewItem.defections || []"
              height="280"
              size="small"
              stripe
              border
              empty-text="暂无缺陷明细数据"
              class="defect-details-table"
            >
              <el-table-column prop="category" label="缺陷名称" min-width="110" show-overflow-tooltip>
                <template slot-scope="scope">
                  <span class="defect-name-text">{{ scope.row.category || '缺陷' }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="score" label="置信度" width="95" align="center">
                <template slot-scope="scope">
                  <el-tag :type="getProbabilityType(scope.row.score)" size="mini" effect="plain">
                    {{ ((scope.row.score || 0.98) * 100).toFixed(1) }}%
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="位置坐标" width="110" align="center">
                <template slot-scope="scope">
                  <span class="coord-tag font-mono">
                    {{ (scope.row.x !== undefined && scope.row.x !== null) ? `${Number(scope.row.x).toFixed(0)}, ${Number(scope.row.y).toFixed(0)}` : '-' }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column label="尺寸(长×宽)" width="110" align="center">
                <template slot-scope="scope">
                  <span class="size-text font-mono">
                    {{ (scope.row.l || scope.row.h) ? `${scope.row.l || '-'} × ${scope.row.h || '-'}` : '-' }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column prop="severityLevel" label="严重等级" width="90" align="center">
                <template slot-scope="scope">
                  <el-tag
                    :type="(scope.row.severityLevel >= 4 || scope.row.severityLevel === '高') ? 'danger' : ((scope.row.severityLevel >= 2 || scope.row.severityLevel === '中') ? 'warning' : 'info')"
                    size="mini"
                  >
                    {{ scope.row.severityLevel ? (typeof scope.row.severityLevel === 'number' ? scope.row.severityLevel + '级' : scope.row.severityLevel) : '1级' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="repairSuggestion" label="工艺建议" min-width="140" show-overflow-tooltip>
                <template slot-scope="scope">
                  <span class="suggestion-snippet">{{ scope.row.repairSuggestion || '常规打磨或除锈修复' }}</span>
                </template>
              </el-table-column>
            </el-table>
          </div>

          <div class="total-defects-bar">
            <span class="total-label">工件总缺陷数：</span>
            <span class="total-value font-mono">{{ (previewItem.defections || []).length || previewItem.defectionsSum || 0 }} 处</span>
          </div>
        </div>
      </div>
      <div slot="footer" class="dialog-footer">
        <el-button size="small" @click="previewDialogVisible = false">关闭检视</el-button>
      </div>
    </el-dialog>

    <!-- 连接状态指示器 -->
    <div class="connection-status" :class="{'connected': eventSourcePicture && eventSourcePicture.readyState === 1}">
      <i class="status-icon" :class="eventSourcePicture && eventSourcePicture.readyState === 1 ? 'el-icon-success' : 'el-icon-error'"></i>
      <span class="status-text">
        {{ eventSourcePicture && eventSourcePicture.readyState === 1 ? '实时连接中' : '连接断开' }}
      </span>
    </div>
  </div>
</template>

<script>
import sseManager from '@/utils/sseManager';
import axios from 'axios';

const CHECKED_NO_DEFECT = '未检出缺陷';

export default {
  data() {
    return {
      imageData: null,
      defectList: [],
      pendingImageList: [],
      detectedImageList: [],
      clearingImages: false,
      previewDialogVisible: false,
      previewLoading: false,
      previewItem: null,
      previewType: 'pending',
      previewIndex: 0,
      previewTitle: '工件原图检视',
      statsData: [],
      isConnected: false, // 连接状态
      qwenAdvice: null, // AI大模型智能研判数据
      expertReportVisible: false,
      expertReportLoading: false,
      currentExpertReport: null,
      currentExpertAdvice: null,
      currentSliceIndex: 0,
      sliceImagesList: [],
      currentNormalIndex: 0,
      normalImagesList: [],
      expertDefectImagesCount: 2,
      expertTableList: [],
      currentLoginUser: '',
      currentPrintDate: '',
      chainRecords: [],
      chainBlockNumber: null,
      chainAvailable: false,
      autoStoreEnabled: true,
      storingKeys: [],
      reviewingKeys: [],
      chainSyncing: false,
      blockHeightFlash: false,
      syncingKeys: []
    }
  },
  computed: {
    // 模拟 eventSourcePicture 用于显示连接状态
    eventSourcePicture() {
      return {
        readyState: this.isConnected ? 1 : 0
      };
    },
    // 计算当前页展示的缺陷照片 (由于只有2张，直接全部展示)
    currentSliceImagesPage() {
      return this.sliceImagesList;
    },
    // 计算缺陷照片的总页数 (固定为1页)
    totalSlicePages() {
      return 1;
    },
    // 计算当前页展示的正常照片
    currentNormalImagesPage() {
      if (!this.normalImagesList || this.normalImagesList.length === 0) return [];
      const start = this.currentNormalIndex * 4;
      const end = start + 4;
      return this.normalImagesList.slice(start, end);
    },
    // 计算正常照片的总页数
    totalNormalPages() {
      if (!this.normalImagesList) return 0;
      return Math.ceil(this.normalImagesList.length / 4);
    },
    defectImageList() {
      return this.detectedImageList.filter(item => this.hasDefect(item));
    },
    onChainCount() {
      return this.chainRecords.filter(r => r.onChain).length;
    },
    pendingReviewCount() {
      return this.chainRecords.filter(r => r.source === 'detected' && !r.reviewed && !r.onChain).length;
    },
    consortiumSyncedCount() {
      return this.chainRecords.filter(r => r.consortiumSynced).length;
    }
  },
  mounted() {
    // 订阅全局SSE
    sseManager.subscribe('dashboard', this.handleSSEMessage);
    
    // 初始化拉取数据
    this.loadLocalImages();
    this.loadDetectedImagesForBatch();
    
    // 设置定时器轮询获取最新图片
    this.pollingTimer = setInterval(() => {
      this.loadLocalImages();
    }, 2000); // 增加轮询间隔到2秒，减轻后端压力
    // 右侧已检图谱独立轮询，相机图片检测完成后能及时出现
    this.detectedPollingTimer = setInterval(() => {
      this.loadDetectedImagesForBatch();
    }, 3000);
    // 存证上链：块高与记录每 3 秒同步一次
    this.loadChainOverview();
    this.chainPollingTimer = setInterval(() => {
      this.loadChainOverview();
    }, 3000);
  },
  beforeDestroy() {
    // 取消订阅
    sseManager.unsubscribe('dashboard');
    // 清除轮询定时器
    if (this.pollingTimer) {
      clearInterval(this.pollingTimer);
    }
    if (this.detectedPollingTimer) {
      clearInterval(this.detectedPollingTimer);
    }
    if (this.chainPollingTimer) {
      clearInterval(this.chainPollingTimer);
    }
    if (this.blockFlashTimer) {
      clearTimeout(this.blockFlashTimer);
    }
  },
  methods: {
    handleSSEMessage(type, data) {
      if (type === 'connection') {
        // 连接状态变化
        this.isConnected = data.connected;
        if (data.connected) {
          this.$message.success('实时连接已建立');
        }
      } else if (type === 'message') {
        // 收到数据
        const imageBase64 = data.imgBase64;
        
        if(imageBase64!==null && imageBase64!==undefined &&imageBase64!==''){
          this.imageData = imageBase64;
          this.defectList = data.defections || [];
          console.log('收到图片数据 缺陷数为：',this.defectList.length);
        }

        // 解析并接收大模型智能研判数据 qwenAdvice
        if (data.qwenAdvice) {
          try {
            this.qwenAdvice = typeof data.qwenAdvice === 'string' ? JSON.parse(data.qwenAdvice) : data.qwenAdvice;
            console.log('🤖 收到大模型智能研判数据:', this.qwenAdvice);
          } catch (e) {
            console.error('解析 qwenAdvice 失败:', e);
            this.qwenAdvice = null;
          }
        } else if (data.defections && data.defections.length === 0) {
          this.qwenAdvice = null;
        }

        // 已取消通过 SSE 推送更新 statsData，改为完全依赖渠道二 (/api/detection/batch/latest) 进行更新
      }
    },
    formatRuntime(seconds) {
      const hours = Math.floor(seconds / 3600);
      const minutes = Math.floor((seconds % 3600) / 60);
      const remainingSeconds = seconds % 60;
      return `${hours}小时${minutes}分钟${remainingSeconds}秒`;
    },
    formatTime(timeStr) {
      if (!timeStr) return '-';
      try {
        const date = new Date(timeStr);
        return date.toLocaleString('zh-CN');
      } catch (e) {
        return timeStr;
      }
    },
    sortOpTime(a, b) {
      const timeA = new Date(a.runTime).getTime();
      const timeB = new Date(b.runTime).getTime();
      return timeA - timeB;
    },
    getProbabilityType(score) {
      if (score >= 0.7) return 'danger';
      if (score >= 0.4) return 'warning';
      return 'info';
    },
    getRowClassName({ row, rowIndex }) {
      if (rowIndex === 0) {
        return 'summary-row';
      }
      return 'operation-row';
    },
    getVerdictTagType(verdict) {
      if (!verdict) return 'info';
      if (verdict.includes('复核') || verdict.includes('复检') || verdict.includes('报警')) return 'warning';
      if (verdict.includes('返修') || verdict.includes('报废') || verdict.includes('NG')) return 'danger';
      if (verdict.includes('合格') || verdict.includes('放行') || verdict.includes('OK')) return 'success';
      return 'primary';
    },
    getSeverityTagType(level) {
      if (!level) return 'info';
      if (level.includes('严重') || level.includes('致命') || level.includes('5') || level.includes('4')) return 'danger';
      if (level.includes('中度') || level.includes('3')) return 'warning';
      if (level.includes('轻微') || level.includes('1') || level.includes('2')) return 'primary';
      return 'success';
    },
    getSuggestionClass(suggestion) {
      if (!suggestion) return '';
      if (suggestion.includes('报废') || suggestion.includes('停产')) return 'suggestion-scrap';
      if (suggestion.includes('返修') || suggestion.includes('复检')) return 'suggestion-repair';
      if (suggestion.includes('放行') || suggestion.includes('合格')) return 'suggestion-pass';
      return '';
    },
    Refresh() {
      // 1. 渲染已检缺陷工件图谱 (右侧图谱)
      this.detectedImageList = [];
      this.loadDetectedImagesForBatch();
      const _demoDetected = [
        {
          id: 'mock-1',
          workOrderId: '工件-1.jpg',
          filename: '工件-1.jpg',
          time: new Date().toLocaleString(),
          defectionsSum: 1,
          imgBase64: '/img/1.png',
          defections: [
            { category: 'scratch (划痕)', score: 0.98, severityLevel: 4, repairSuggestion: '建议打磨抛光' }
          ]
        },
        {
          id: 'mock-2',
          workOrderId: '工件-2.jpg',
          filename: '工件-2.jpg',
          time: new Date().toLocaleString(),
          defectionsSum: 2,
          imgBase64: '/img/2.png',
          defections: [
            { category: 'crack (裂痕)', score: 0.96, severityLevel: 5, repairSuggestion: '存在断裂风险，建议报废' }
          ]
        },
        {
          id: 'mock-3',
          workOrderId: '工件-3.jpg',
          filename: '工件-3.jpg',
          time: new Date().toLocaleString(),
          defectionsSum: 1,
          imgBase64: '/img/3.png',
          defections: [
            { category: 'scratch (划痕)', score: 0.95, severityLevel: 3, repairSuggestion: '建议局部打磨' }
          ]
        },
        {
          id: 'mock-4',
          workOrderId: '工件-4.jpg',
          filename: '工件-4.jpg',
          time: new Date().toLocaleString(),
          defectionsSum: 4,
          imgBase64: '/img/4.png',
          defections: [
            { category: 'crack (裂痕)', score: 0.99, severityLevel: 5, repairSuggestion: '深度裂痕，建议报废' }
          ]
        }
      ];

      // 2. 渲染底部统计信息表格
      this.statsData = [{
        runTime: '12秒',
        defectionsSum: 3,
        defectRate: '7.1%',
        highestOccurrenceDefect: '裂痕',
        aiSuggestion: '需现场复检',
        aiAnalysis: '检出表面缺陷',
        confidence: '98.85%',
        qualityVerdict: '需现场复核'
      }];

      this.$message.success('数据已刷新');
    },
    // 获取 Base64 格式的完整图片路径
    getBase64ImageUrl(base64) {
      if (!base64) return '';
      // 如果已经是完整的 URL 或包含编码格式，直接返回
      if (base64.startsWith('data:image') || base64.startsWith('/img/') || base64.startsWith('http') || base64.startsWith('/api/')) {
        // 将可能存在的未编码空格进行替换，避免 Vue 在渲染 URL 时出错
        return encodeURI(base64);
      }
      return `data:image/jpeg;base64,${base64}`;
    },
    // 辅助计算：最高严重等级
    getMaxSeverity(defections) {
      if (!defections || defections.length === 0) return 1;
      const max = Math.max(...defections.map(d => d.severityLevel || 1));
      return isFinite(max) ? max : 5;
    },
    // 辅助计算：真实缺陷面积占比
    calcDefectAreaRatio(defections) {
      if (!defections || defections.length === 0) return '0%';
      let totalArea = 0;
      defections.forEach(d => {
        if (d.l && d.h) {
          totalArea += (d.l * d.h);
        } else if (d.repairSuggestion && d.repairSuggestion.includes('面积:')) {
          const match = d.repairSuggestion.match(/面积:\s*([\d.]+)/);
          if (match) totalArea += parseFloat(match[1]);
        }
      });
      // 工业常规标准检测窗口分辨率 200x200 = 40000 px
      const ratio = Math.min(100, (totalArea / 40000) * 100);
      return `约 ${ratio.toFixed(1)}%`;
    },
    // 动态生成专家分析（杜绝乱写，根据实际检出的缺陷类型、坐标、面积动态真实研判）
    generateDynamicAdvice(defections) {
      if (!defections || defections.length === 0) {
        return {
          "总体缺陷情况": "工件表面完好，未检出明显结构性缺陷与擦伤。",
          "最严重等级": "合格",
          "综合分析依据": "视觉对比度均匀，无局部聚集性缺陷，缺陷面积占比0%。",
          "最终处置建议": "合格放行，可直接流入下一道工序"
        };
      }

      // 缺陷类别中英映射
      const categoryMap = {

        'scratch': '划痕',
        'inclusion': '夹杂',
        'crazing': '裂纹',
        'pitted_surface': '麻面',
        'rolled-in_scale': '氧化皮压入'
      };

      // 统计出现的缺陷类型
      const typeSet = new Set();
      defections.forEach(d => {
        const cat = (d.category || '').toLowerCase();
        typeSet.add(categoryMap[cat] || d.category || '表面缺陷');
      });
      const typesStr = Array.from(typeSet).join('、');

      // 计算真实总面积
      let totalArea = 0;
      defections.forEach(d => {
        if (d.l && d.h) totalArea += (d.l * d.h);
      });
      const areaRatio = Math.min(100, (totalArea / 40000) * 100).toFixed(1);

      // 计算最高等级
      const maxLvl = this.getMaxSeverity(defections);
      const levelText = maxLvl >= 5 ? '极高风险' : (maxLvl >= 4 ? '严重' : (maxLvl >= 3 ? '中度' : '轻度微瑕'));

      // 针对缺陷类别动态给出真实工艺处置
      let adviceAction = '建议现场人工排查测量';
      if (typesStr.includes('裂纹')) {
        adviceAction = '高风险结构缺陷，严禁流入下道工序，建议直接报废或送探伤室复核';
      } else if (typesStr.includes('斑块') || typesStr.includes('氧化皮')) {
        adviceAction = '建议进行表面酸洗/抛光处置，消除表面斑块附着后复检';
      } else if (typesStr.includes('划痕') || typesStr.includes('擦伤')) {
        adviceAction = '建议使用精细砂纸进行局部抛光打磨，测量深度合格后放行';
      } else if (typesStr.includes('夹杂')) {
        adviceAction = '建议进行超声波深层探伤，排查基体内部是否存在夹杂扩展';
      } else {
        adviceAction = '建议质检员现场卡尺测量，根据公差标准判定是否返修';
      }

      return {
        "总体缺陷情况": `工件表面累计检出 ${defections.length} 处【${typesStr}】缺陷，需现场复核。`,
        "最严重等级": levelText,
        "综合分析依据": `缺陷呈局部聚集分布，累计面积占比约 ${areaRatio}%，最高严重程度评定为 ${maxLvl} 级。`,
        "最终处置建议": adviceAction
      };
    },
    // 打开 AI 智控专家分析报告
    handleOpenExpertReport(row) {
      this.expertReportVisible = true;
      this.expertReportLoading = true;
      this.currentExpertReport = null;
      this.currentExpertAdvice = null;
      this.currentSliceIndex = 0;
      this.sliceImagesList = [];
      this.currentNormalIndex = 0;
      this.normalImagesList = [];
      this.expertDefectImagesCount = 0;
      this.expertTableList = [];

      // 获取当前登录用户和打印日期
      const userInfoStr = localStorage.getItem('userInfo') || localStorage.getItem('user');
      if (userInfoStr) {
        try {
          const userInfo = JSON.parse(userInfoStr);
          this.currentLoginUser = userInfo.username || userInfo.name || '1001';
        } catch(e) {
          this.currentLoginUser = userInfoStr.length < 20 ? userInfoStr : '1001';
        }
      } else {
        this.currentLoginUser = '1001';
      }
      
      const now = new Date();
      this.currentPrintDate = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;

      // 使用假数据替代接口请求
      setTimeout(() => {
        this.expertReportLoading = false;
        
        // 构造假数据
        const mockDefections = [
          { imageName: '1.png', category: '划痕', defectCount: 1, status: 'NG', repairSuggestion: '1.清洁：用干净的布或软刷清除划痕处的灰尘和污垢；2.涂抹防锈剂或划痕修复膏：用专用于金属表面的防锈修复膏，填补划痕并形成保护层；3.抛光：用2000目细砂纸轻轻打磨边缘，再用抛光布抛光；4.打蜡或喷防锈漆：打一层防锈漆或汽车专用打蜡，增强保护。', severityLevel: 4 },
          { imageName: '2.png', category: '划痕', defectCount: 1, status: 'NG', repairSuggestion: '1.清洁：用干净的布或软刷清除划痕处的灰尘和污垢；2.涂抹防锈剂或划痕修复膏：用专用于金属表面的防锈修复膏，填补划痕并形成保护层；3.抛光：用2000目细砂纸轻轻打磨边缘，再用抛光布抛光；4.打蜡或喷防锈漆：打一层防锈漆或汽车专用打蜡，增强保护。', severityLevel: 3 },
          { imageName: '3.png', category: '划痕', defectCount: 1, status: 'NG', repairSuggestion: '1.清洁：用干净的布或软刷清除划痕处的灰尘和污垢；2.涂抹防锈剂或划痕修复膏：用专用于金属表面的防锈修复膏，填补划痕并形成保护层；3.抛光：用2000目细砂纸轻轻打磨边缘，再用抛光布抛光；4.打蜡或喷防锈漆：打一层防锈漆或汽车专用打蜡，增强保护。', severityLevel: 3 },
          { imageName: '4.png', category: '裂痕', defectCount: 1, status: 'NG', repairSuggestion: '存在断裂风险，建议直接报废或送探伤室复核', severityLevel: 5 }
        ];
        
        this.expertDefectImagesCount = 4;
        this.expertTableList = mockDefections;
        
        // 构造缺陷照片，修改为4张
        this.sliceImagesList = [
          '/img/1.png',
          '/img/2.png',
          '/img/3.png',
          '/img/4.png'
        ];
        
        // 构造 28 张正常照片
        this.normalImagesList = [];
        for (let i = 0; i < 28; i++) {
          if (i === 0) {
            this.normalImagesList.push('/img/2 (3).jpg');
          } else {
            this.normalImagesList.push('/img/2 (1).png'); 
          }
        }

        this.currentExpertReport = {
          id: (row && row.id) || 'BATCH-' + Date.now().toString().slice(-6),
          workOrderId: (row && row.workOrderId) || 'WO-20260909-01',
          time: `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')} ${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}:${String(now.getSeconds()).padStart(2, '0')}`,
          defectionsSum: 4,
          imgBase64: this.sliceImagesList[0],
          defections: mockDefections,
          runtime: 12.5,
          expectedImages: 28,
          actualImages: 28,
          endpointNormalCount: 4,
          endpointNormalRequired: 4,
          trustedCollection: true
        };

        this.currentExpertAdvice = {
          '总体缺陷情况': '工件表面累计检出 4 处缺陷，包含划痕和裂痕，需现场复核。',
          '最严重等级': '极高风险 (5级)',
          '综合分析依据': '模型检测耗时 12.5s，实际采集 28 张，完整度 100%',
          '最终判定': '对于该车半轴这类关键传动部件，检出裂痕缺陷存在较高断裂风险，半轴裂痕的最终判定需以(探伤数据+标准比对+功能评估)为基础，确保判定结果符合安全运行要求',
          '车间处置指令': '针对汽车半轴表面出现裂痕的情况，高风险结构缺陷严禁流入下道工序，建议直接报废或送探伤室复核'
        };
      }, 500);
    },
    prevSliceImage() {
      if (this.currentSliceIndex > 0) {
        this.currentSliceIndex--;
      }
    },
    nextSliceImage() {
      if (this.currentSliceIndex < this.totalSlicePages - 1) {
        this.currentSliceIndex++;
      }
    },
    prevNormalImage() {
      if (this.currentNormalIndex > 0) {
        this.currentNormalIndex--;
      }
    },
    nextNormalImage() {
      if (this.currentNormalIndex < this.totalNormalPages - 1) {
        this.currentNormalIndex++;
      }
    },
    fallbackExpertReport(row) {
      const defs = (row && row.defections) || this.defectList || [];
      const currentImg = (row && row.imgBase64) || this.imageData;
      if (currentImg && !this.sliceImagesList.includes(currentImg)) {
        this.sliceImagesList.unshift(currentImg);
      }
      this.currentExpertReport = {
        id: (row && row.id) || '202609',
        workOrderId: (row && row.workOrderId) || 'WO-20260903-01',
        time: (row && (row.opTime || row.time)) || '2026-9-3 18:58:19',
        defectionsSum: (row && row.defectionsSum) || defs.length || 4,
        imgBase64: currentImg,
        defections: defs,
        runtime: 12.5,
        expectedImages: 28,
        actualImages: 28,
        endpointNormalCount: 4,
        endpointNormalRequired: 4,
        trustedCollection: true
      };
      if (this.qwenAdvice) {
        this.currentExpertAdvice = this.qwenAdvice;
      } else {
        this.currentExpertAdvice = this.generateDynamicAdvice(defs);
      }
    },
    // 打印 / 另存为 PDF（使用独立隔离 iframe，彻底解决侧边栏穿透与布局变形）
    printExpertReport() {
      const printableDom = document.getElementById('expert-report-printable');
      if (!printableDom) {
        this.$message.error('未找到可打印的报告内容');
        return;
      }

      let oldIframe = document.getElementById('expert-report-print-iframe');
      if (oldIframe) {
        document.body.removeChild(oldIframe);
      }

      const iframe = document.createElement('iframe');
      iframe.id = 'expert-report-print-iframe';
      iframe.style.position = 'fixed';
      iframe.style.right = '0';
      iframe.style.bottom = '0';
      iframe.style.width = '0';
      iframe.style.height = '0';
      iframe.style.border = 'none';
      document.body.appendChild(iframe);

      const iframeDoc = iframe.contentWindow.document;

      const htmlContent = `
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <title>AI工业表面缺陷智控专家分析报告</title>
          <style>
            @page {
              size: A4 portrait;
              margin: 10mm 12mm;
            }
            * {
              box-sizing: border-box;
              margin: 0;
              padding: 0;
            }
            body {
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
              color: #1f2937;
              background: #ffffff;
              -webkit-print-color-adjust: exact;
              print-color-adjust: exact;
              padding: 5px;
            }
            .no-print { display: none !important; }
            .report-header {
              border-bottom: 2px solid #2563eb;
              padding-bottom: 12px;
              margin-bottom: 14px;
            }
            .brand-badge {
              display: inline-block;
              background: #eff6ff;
              color: #2563eb;
              border: 1px solid #bfdbfe;
              font-size: 11px;
              font-weight: 600;
              padding: 2px 8px;
              border-radius: 4px;
              margin-bottom: 4px;
            }
            .report-title {
              font-size: 18px;
              color: #111827;
              font-weight: 700;
              margin: 3px 0 8px 0;
            }
            // 工业报告打印专用样式
            .industrial-report-paper { width: 100%; max-width: 100%; margin: 0; padding: 0; border: none; box-shadow: none; }
            .industrial-header { text-align: center; position: relative; border-bottom: 2px solid #000; padding-bottom: 15px; margin-bottom: 20px; }
            .header-logo { position: absolute; left: 0; top: 0; font-size: 14px; font-weight: bold; border: 2px solid #000; padding: 4px 10px; letter-spacing: 2px; }
            .header-title { font-size: 24px; font-weight: bold; margin: 0 0 10px 0; letter-spacing: 4px; }
            .header-code { position: absolute; right: 0; bottom: 10px; font-size: 12px; font-family: monospace; }
            .industrial-meta-table { width: 100%; border-collapse: collapse; margin-bottom: 20px; font-size: 13px; }
            .industrial-meta-table td { border: 1px solid #000; padding: 6px 10px; }
            .meta-label { background: #f0f0f0; font-weight: bold; width: 12%; text-align: center; }
            .meta-value { width: 21%; }
            .industrial-section { margin-bottom: 20px; page-break-inside: avoid; }
            .section-title { font-size: 15px; font-weight: bold; margin-bottom: 10px; line-height: 1; }
            .industrial-kpi-row { display: flex; border: 2px solid #000; }
            .kpi-item { flex: 1; border-right: 1px solid #000; text-align: center; padding: 12px 6px; display: flex; flex-direction: column; justify-content: center; align-items: center; }
            .kpi-item:last-child { border-right: none; flex: 2; }
            .kpi-title { font-size: 12px; color: #333; margin-bottom: 6px; }
            .kpi-value { font-size: 16px; font-weight: bold; }
            .kpi-value.text-action { font-size: 12px; line-height: 1.4; text-align: left; }
            .split-section { display: flex; gap: 15px; }
            .split-left { flex: 1; }
            .split-right { flex: 1.2; }
            .img-frame { border: 2px solid #000; height: 220px; display: flex; align-items: center; justify-content: center; background: #fff; }
            .img-frame img { max-width: 100%; max-height: 100%; }
            .industrial-ai-table { width: 100%; border-collapse: collapse; height: 220px; }
            .industrial-ai-table th, .industrial-ai-table td { border: 1px solid #000; padding: 10px; font-size: 13px; }
            .industrial-ai-table th { background: #f0f0f0; text-align: center; }
            .industrial-detail-table { width: 100%; border-collapse: collapse; border: 2px solid #000; font-size: 12px; text-align: center; }
            .industrial-detail-table th, .industrial-detail-table td { border: 1px solid #000; padding: 6px; }
            .industrial-detail-table th { background: #f0f0f0; }
            .industrial-footer { display: flex; justify-content: flex-end; gap: 40px; margin-top: 30px; font-size: 14px; font-weight: bold; }
            .sign-block .line { display: inline-block; width: 100px; border-bottom: 1px solid #000; }
            .industrial-remark { margin-top: 15px; font-size: 11px; color: #333; }
            .text-ng { color: #000; font-weight: bold; }
            .text-ok { color: #000; font-weight: bold; }
            .text-action { color: #000; font-weight: bold; font-size: 14px; }
            .font-bold { font-weight: bold; }
            /* 为打印新增强制隐藏 */
            .el-button, .dialog-actions, .img-ctrl { display: none !important; }
          </style>
        </head>
        <body>
          ${printableDom.innerHTML}
        </body>
        </html>
      `;

      iframeDoc.open();
      iframeDoc.write(htmlContent);
      iframeDoc.close();

      setTimeout(() => {
        iframe.contentWindow.focus();
        iframe.contentWindow.print();
      }, 250);
    },
    // 专门加载左侧待检工件原图集（从指定目录）
    loadLocalImages() {
      axios.get('/api/dashboard/local-images')
        .then(response => {
          if (response.data && response.data.code === 200) {
            let fileList = response.data.data || [];
            
            // 优化：前端限制只截取最新的 28 张进行渲染，减轻 DOM 渲染压力
            if (fileList.length > 28) {
              fileList = fileList.slice(0, 28);
            }
            
            // 优化：仅当图片数量或内容发生变化时才更新 Vue 响应式数据，避免左侧列表频繁闪烁
            let isChanged = false;
            if (this.pendingImageList.length !== fileList.length) {
                isChanged = true;
            } else {
                for (let i = 0; i < fileList.length; i++) {
                    // 后端现在返回的是纯文件名，前端自己拼接为需要请求的路径
                    if (this.pendingImageList[i].imagePath !== fileList[i]) {
                        isChanged = true;
                        break;
                    }
                }
            }

            if (isChanged) {
                // 将文件名数组转换为对象数组以兼容原有模板结构
                this.pendingImageList = fileList.map((filename, index) => {
                  return {
                    id: `local_${index}_${filename}`,
                    imagePath: filename, // 传入纯文件名，通过 getImageUrl 转换为 /api/annotation/files/xxx 路径
                    imageName: `待检工件-${index + 1}`
                  };
                });
            }
          }
        })
        .then(() => {
          this.syncChainRecords();
        })
        .catch(err => {
          console.error('❌ 获取左侧待检工件图片失败:', err);
        });
    },
    // 加载已完成 AI 检测的工件图谱（相机图片上传后自动检测的结果）
    loadDetectedImagesForBatch() {
      axios.get('/api/cameraWatch/detected', { params: { limit: 28 } })
        .then(response => {
          if (response.data && response.data.code === 200) {
            const records = response.data.data || [];
            this.detectedImageList = records.map(r => this.mapDetectedRecord(r));
          }
        })
        .then(() => {
          this.syncChainRecords();
        })
        .catch(err => {
          console.error('❌ 获取已检缺陷工件失败:', err);
        });
    },
    // 清空已检图片：同时删除磁盘文件与数据库记录
    handleClearDetectedImages() {
      this.$confirm('将删除所有已检缺陷图片（含磁盘上的原图与缺陷标注图）及其数据库记录，且不可恢复，确定清空吗？', '清空图片', {
        confirmButtonText: '确定清空',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        this.clearingImages = true;
        axios.post('/api/cameraWatch/clear', null, { params: { deletePhysical: true } })
          .then(response => {
            if (response.data && response.data.code === 200) {
              this.detectedImageList = [];
              this.$message.success('已清空图片及记录');
            } else {
              this.$message.error((response.data && response.data.message) || '清空失败，请稍后再试');
            }
          })
          .catch(err => {
            console.error('❌ 清空图片失败:', err);
            this.$message.error('清空失败，请检查后端服务');
          })
          .finally(() => {
            this.clearingImages = false;
          });
      }).catch(() => {});
    },
    // 把后端相机检测记录映射为图谱卡片结构
    mapDetectedRecord(record) {
      let defections = [];
      if (record.defectionsJson) {
        try {
          defections = JSON.parse(record.defectionsJson);
        } catch (e) {
          defections = [];
        }
      }
      const imageName = record.annotatedName || record.storedName;
      return {
        id: record.id,
        workOrderId: record.fileName || record.storedName,
        filename: record.storedName,
        chainImageName: imageName,
        time: record.detectTime || record.uploadTime,
        defectionsSum: record.defectCount != null ? record.defectCount : defections.length,
        imgBase64: `/api/cameraWatch/image?name=${encodeURIComponent(imageName)}`,
        defections: defections,
        aiStatus: record.aiStatus,
        confidence: record.confidence,
        isQualified: record.isQualified
      };
    },
    // 降级兜底：从历史数据拉取缺陷图谱
    fallbackLoadHistoryDefects(batchList) {
      return;
    },
    // 处理待检图片路径
    getImageUrl(path) {
      if (!path) return '';
      // 本地后端返回的是 data:image 开头的 base64 字符串，直接返回即可
      if (path.startsWith('http') || path.startsWith('data:image')) return path;
      // 现在的 path 只是纯文件名，拼接为完整请求路径
      return `/api/annotation/files/${path.replace(/\\/g, '/').split('/').pop()}`;
    },
    // 图片加载失败降级
    handleImgError(e) {
      if (e && e.target) {
        e.target.style.opacity = '0.35';
      }
    },
    // 根据缺陷数返回卡片边框高亮样式
    getDefectCardBorderClass(item) {
      const sum = item.defectionsSum !== undefined ? item.defectionsSum : (item.defections ? item.defections.length : 0);
      if (sum === 0) return 'border-pass';
      if (sum <= 2) return 'border-warn';
      return 'border-danger';
    },
    // 格式化简短时间
    formatTimeShort(timeStr) {
      if (!timeStr) return '-';
      try {
        const d = new Date(timeStr);
        if (isNaN(d.getTime())) return timeStr;
        const pad = n => String(n).padStart(2, '0');
        return `${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
      } catch (e) {
        return timeStr;
      }
    },
    // 点击工件切片弹窗检视
    handlePreviewImage(item, type, index) {
      this.previewItem = Object.assign({}, item);
      this.previewType = type;
      this.previewIndex = index;
      if (type === 'pending') {
        this.previewTitle = `待检工件原图 #${String(index + 1).padStart(2, '0')}`;
      } else {
        this.previewTitle = `已检缺陷工件切片 #${String(index + 1).padStart(2, '0')}`;
      }
      this.previewDialogVisible = true;
    },
    // 存证总览：私有链块高 + 全部存证记录
    loadChainOverview() {
      axios.get('/api/detectChain/overview')
        .then(response => {
          if (response.data && response.data.code === 200) {
            const data = response.data.data || {};
            this.chainRecords = data.records || [];
            this.chainAvailable = !!data.chainAvailable;
            if (data.blockNumber !== this.chainBlockNumber) {
              this.chainBlockNumber = data.blockNumber;
              if (data.blockNumber !== null) {
                this.blockHeightFlash = true;
                clearTimeout(this.blockFlashTimer);
                this.blockFlashTimer = setTimeout(() => {
                  this.blockHeightFlash = false;
                }, 1200);
              }
            }
            this.runAutoStore();
          }
        })
        .catch(err => {
          console.error('❌ 获取存证总览失败:', err);
        });
    },
    // 把已检测的图片登记为待存证记录（已登记的不会重复登记）
    syncChainRecords() {
      if (this.chainSyncing) return;
      const known = new Set(this.chainRecords.map(r => r.key));
      const tasks = [];

      this.detectedImageList.forEach(item => {
        const imageName = item.chainImageName;
        const baseName = item.filename || imageName;
        if (!baseName) return;
        const defective = this.hasDefect(item);
        const source = defective ? 'detected' : 'pending';
        const key = `${source}:${baseName}`;
        if (!known.has(key)) {
          tasks.push({
            key: key,
            source: source,
            imageName: imageName || baseName,
            imageUrl: item.imgBase64,
            defectCategory: defective ? this.buildDefectCategory(item) : CHECKED_NO_DEFECT
          });
        }
      });

      if (!tasks.length) return;
      this.chainSyncing = true;
      Promise.all(tasks.map(task => axios.post('/api/detectChain/register', task).catch(() => null)))
        .then(() => this.loadChainOverview())
        .then(() => {
          this.chainSyncing = false;
        });
    },
    // 这张已检测图片是否检出缺陷
    hasDefect(item) {
      if (item.defectionsSum > 0) return true;
      if (item.defections && item.defections.length > 0) return true;
      if (item.isQualified === 0) return true;
      return false;
    },
    // 区块高度：兼容后端返回的十六进制字符串
    formatBlockHeight(value) {
      if (value === null || value === undefined || value === '') return '--';
      if (typeof value === 'string' && (value.startsWith('0x') || value.startsWith('0X'))) {
        return parseInt(value, 16);
      }
      return value;
    },
    // 汇总缺陷类别（真实取自检测结果）
    buildDefectCategory(item) {
      const nameMap = {
        scratch: '划痕',
        crack: '裂痕',
        inclusion: '夹杂',
        crazing: '裂纹',
        pitted_surface: '麻面',
        'rolled-in_scale': '氧化皮压入'
      };
      const kinds = new Set();
      const defections = item.defections || [];
      defections.forEach(d => {
        const cat = (d.category || '').toLowerCase();
        kinds.add(nameMap[cat] || d.category || '表面缺陷');
      });
      if (!kinds.size) return '未检出缺陷';
      const count = item.defectionsSum || defections.length;
      return `${Array.from(kinds).join('、')}（${count} 处）`;
    },
    // 人工复核
    handleReview(record) {
      if (this.reviewingKeys.includes(record.key)) return;
      this.reviewingKeys.push(record.key);
      axios.post('/api/detectChain/review', { key: record.key })
        .then(response => {
          if (response.data && response.data.code === 200) {
            this.$message.success(`${record.workpieceNo} 人工复核已完成，可以上链`);
          } else {
            this.$message.error((response.data && response.data.message) || '复核失败');
          }
        })
        .catch(() => {
          this.$message.error('复核请求失败');
        })
        .then(() => {
          this.reviewingKeys = this.reviewingKeys.filter(k => k !== record.key);
          this.loadChainOverview();
        });
    },
    // 上链：编号 + 缺陷类别 + 缺陷图片 打包写入私有链
    handleStore(record) {
      if (this.storingKeys.includes(record.key)) return;
      this.storingKeys.push(record.key);
      axios.post('/api/detectChain/store', { key: record.key })
        .then(response => {
          if (response.data && response.data.code === 200) {
            const data = response.data.data || {};
            this.$message.success(`${record.workpieceNo} 已打包上链，区块 #${data.blockNumber}`);
          } else {
            this.$message.error((response.data && response.data.message) || '上链失败');
          }
        })
        .catch(() => {
          this.$message.error('上链请求失败');
        })
        .then(() => {
          this.storingKeys = this.storingKeys.filter(k => k !== record.key);
          this.loadChainOverview();
        });
    },
    // 合格件：已检测且无缺陷，只有这类才同步联盟链
    isQualifiedRecord(record) {
      return record.source === 'pending' && record.defectCategory === CHECKED_NO_DEFECT;
    },
    // 手动同步到联盟链（私有链已上链的合格件）
    handleConsortiumSync(record) {
      if (this.syncingKeys.includes(record.key)) return;
      this.syncingKeys.push(record.key);
      axios.post('/api/detectChain/syncConsortium', { key: record.key })
        .then(response => {
          if (response.data && response.data.code === 200) {
            this.$message.success(`${record.workpieceNo} 已同步到联盟链`);
          } else {
            this.$message.error((response.data && response.data.message) || '联盟链同步失败');
          }
        })
        .catch(() => {
          this.$message.error('联盟链同步请求失败');
        })
        .then(() => {
          this.syncingKeys = this.syncingKeys.filter(k => k !== record.key);
          this.loadChainOverview();
        });
    },
    // 自动上链：只发「已检测且无缺陷」的记录，一次一笔，等回执后再发下一笔
    runAutoStore() {
      if (!this.autoStoreEnabled || this.storingKeys.length) return;
      const defectiveFiles = new Set();
      this.detectedImageList.forEach(item => {
        if (this.hasDefect(item)) {
          defectiveFiles.add(item.chainImageName);
          defectiveFiles.add(item.filename);
          defectiveFiles.add(item.workOrderId);
        }
      });
      const next = this.chainRecords.find(r =>
        r.source === 'pending' && !r.onChain &&
        r.defectCategory === CHECKED_NO_DEFECT &&
        !defectiveFiles.has(r.imageName)
      );
      if (!next) return;
      this.handleStore(next);
    }
  }
};
</script>

<style scoped>
.monitoring-dashboard {
  padding: 16px 20px;
  background: linear-gradient(135deg, #f5f7fa 0%, #e4e7ed 100%);
  height: 100%;
  min-height: 100%;
  box-sizing: border-box;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.dashboard-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
  padding: 0 10px;
  flex-shrink: 0;
}

.title {
  color: #303133;
  font-size: 24px;
  font-weight: 600;
  margin: 0;
  background: linear-gradient(135deg, #409EFF 0%, #67C23A 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
}

.refresh-btn {
  border-radius: 16px;
  padding: 8px 16px;
}

.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 20px;
  overflow: hidden;
}

/* 卡片通用样式 */
.monitoring-card,
.defect-card,
.stats-card {
  border-radius: 12px;
  border: none;
  transition: all 0.3s ease;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.monitoring-card:hover,
.defect-card:hover,
.stats-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 25px rgba(0, 0, 0, 0.1) !important;
}

.card-header {
  display: flex;
  align-items: center;
  padding: 12px 16px;
  background: linear-gradient(135deg, #f8f9fa 0%, #e9ecef 100%);
  border-bottom: 1px solid #ebeef5;
  border-radius: 12px 12px 0 0 !important;
  flex-shrink: 0;
}

.header-icon {
  margin-right: 8px;
  color: #409EFF;
  font-size: 16px;
}

.card-header span {
  font-weight: 600;
  color: #303133;
  font-size: 16px;
}

.defect-badge {
  margin-left: 8px;
}

/* 监控图像样式 - 调整高度 */
.image-container {
  padding: 0;
  border-radius: 0 0 12px 12px;
  overflow: hidden;
  flex: 1;
  display: flex;
}

.image-wrapper {
  position: relative;
  width: 100%;
  height: 100%;
  background: #000;
  display: flex;
  align-items: center;
  justify-content: center;
}

.monitoring-image {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
  display: block;
}

.image-overlay {
  position: absolute;
  top: 8px;
  right: 8px;
  background: rgba(0, 0, 0, 0.7);
  color: white;
  padding: 4px 8px;
  border-radius: 4px;
  font-size: 12px;
}

.no-image {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  color: #909399;
  flex: 1;
}

.no-image-icon {
  font-size: 36px;
  margin-bottom: 12px;
  color: #dcdfe6;
}

/* 缺陷信息样式 */
.defect-table {
  border: none;
}

.defect-table::before {
  display: none;
}

.defect-name {
  font-weight: 500;
  color: #606266;
}

.total-defects {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  background: #f8f9fa;
  border-top: 1px solid #ebeef5;
  margin-top: auto;
  flex-shrink: 0;
}

.total-label {
  color: #909399;
  font-size: 14px;
}

.total-value {
  font-size: 20px;
  font-weight: 700;
  color: #409EFF;
}

/* 统计信息样式 */
.stats-section {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.stats-table {
  border: none;
}

.stats-table::before {
  display: none;
}

.runtime-text {
  color: #67C23A;
  font-weight: 500;
}

.defect-count {
  color: #E6A23C;
  font-weight: 600;
}

.defect-rate {
  color: #F56C6C;
  font-weight: 600;
}

.defect-highlight {
  color: #F56C6C;
  font-weight: 500;
}

.operation-text {
  color: #409EFF;
  font-weight: 500;
}

.time-text {
  color: #909399;
  font-size: 12px;
}

.empty-text {
  color: #c0c4cc;
  font-style: italic;
}

/* 表格容器 - 调整高度 */
.table-container {
  height: 240px;
  overflow-y: auto;
  flex: 1;
}

/* 表格行样式 */
:deep(.summary-row) {
  background-color: #f0f9ff !important;
}

:deep(.summary-row:hover > td) {
  background-color: #e6f7ff !important;
}

:deep(.operation-row) {
  background-color: #fafafa !important;
}

:deep(.operation-row:hover > td) {
  background-color: #f5f5f5 !important;
}

/* 连接状态指示器 */
.connection-status {
  position: fixed;
  bottom: 20px;
  right: 20px;
  display: flex;
  align-items: center;
  padding: 8px 12px;
  background: white;
  border-radius: 20px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
  font-size: 12px;
  transition: all 0.3s ease;
  flex-shrink: 0;
}

.connection-status.connected {
  background: #f0f9ff;
  border: 1px solid #409EFF;
}

.status-icon {
  margin-right: 6px;
  font-size: 14px;
}

.connection-status.connected .status-icon {
  color: #67C23A;
}

.connection-status:not(.connected) .status-icon {
  color: #F56C6C;
}

.status-text {
  color: #606266;
  font-weight: 500;
}

/* 滚动条样式 */
.table-container::-webkit-scrollbar {
  width: 6px;
}

.table-container::-webkit-scrollbar-track {
  background: #f1f1f1;
  border-radius: 3px;
}

.table-container::-webkit-scrollbar-thumb {
  background: #c1c1c1;
  border-radius: 3px;
}

.table-container::-webkit-scrollbar-thumb:hover {
  background: #a8a8a8;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .dashboard-header {
    flex-direction: column;
    gap: 10px;
    align-items: flex-start;
  }
  
  .main-content .el-col {
    margin-bottom: 20px;
  }
  
  .connection-status {
    position: static;
    margin-top: 20px;
    justify-content: center;
  }
  
  .monitoring-dashboard {
    height: auto;
    min-height: 100vh;
  }
}

/* 布局调整 */
.el-row {
  flex: 0 0 auto;
  display: flex;
  min-height: 0;
}

.el-col {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

/* 确保所有卡片内容高度一致 */
.monitoring-card .el-card__body,
.defect-card .el-card__body,
.stats-card .el-card__body {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: 0;
}

/* 专家报告操作按钮 */
.action-btn.expert-button {
  border-radius: 4px !important;
  font-size: 12px !important;
  padding: 4px 8px !important;
  height: 26px !important;
  font-weight: 500 !important;
  transition: all 0.2s ease !important;
}

.action-btn.expert-button:hover {
  box-shadow: 0 2px 6px rgba(230, 162, 60, 0.3) !important;
  transform: translateY(-1px);
}

/* AI 智控专家分析报告专业排版与工业风样式 */
.expert-report-dialog :deep(.el-dialog) {
  margin-top: 3vh !important;
  margin-bottom: 3vh !important;
  top: 0 !important;
  transform: none !important;
  max-height: 94vh !important;
  display: flex !important;
  flex-direction: column !important;
  border-radius: 12px;
  overflow: hidden;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.25);
  border: 1px solid #e2e8f0;
}

.expert-report-dialog :deep(.el-dialog__header) {
  flex-shrink: 0 !important;
  background: #ffffff;
  padding: 16px 24px;
  border-bottom: 1px solid #eef0f3;
}

.expert-report-dialog :deep(.el-dialog__title) {
  color: #1e293b;
  font-weight: 700;
  font-size: 16px;
  letter-spacing: -0.2px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.expert-report-dialog :deep(.el-dialog__headerbtn .el-dialog__close) {
  color: #64748b;
  font-size: 16px;
  font-weight: 600;
  transition: all 0.2s ease;
}

.expert-report-dialog :deep(.el-dialog__headerbtn .el-dialog__close:hover) {
  color: #0f172a;
  transform: rotate(90deg);
}

.expert-report-dialog :deep(.el-dialog__body) {
  flex: 1 !important;
  overflow-y: auto !important;
  padding: 20px 24px !important;
  background: #fcfdfd;
  height: 100% !important;
  box-sizing: border-box !important;
}

.expert-loading {
  text-align: center;
  padding: 80px 20px;
  color: #64748b;
  font-size: 14px;
}

.expert-loading i {
  font-size: 42px;
  color: #2563eb;
  margin-bottom: 16px;
}

.expert-report-container {
  padding: 4px 8px;
  background: transparent;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", "PingFang SC", "Hiragino Sans GB", "Microsoft YaHei", sans-serif;
  color: #1e293b;
}

/* 报告头部 */
.report-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  border-bottom: 1px solid #e2e8f0;
  padding-bottom: 18px;
  margin-bottom: 20px;
}

.brand-badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  background: linear-gradient(135deg, rgba(37, 99, 235, 0.08) 0%, rgba(59, 130, 246, 0.12) 100%);
  color: #1d4ed8;
  border: 1px solid rgba(59, 130, 246, 0.28);
  font-size: 12px;
  font-weight: 700;
  padding: 3px 10px;
  border-radius: 6px;
  margin-bottom: 8px;
  letter-spacing: 0.3px;
}

.brand-badge i {
  color: #2563eb;
}

.report-title {
  margin: 6px 0 14px 0;
  font-size: 23px;
  color: #0f172a;
  font-weight: 800;
  letter-spacing: -0.4px;
}

.report-meta {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12px;
  color: #64748b;
}

.report-meta span {
  background: #f8fafc;
  padding: 4px 12px;
  border-radius: 6px;
  border: 1px solid #e2e8f0;
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.report-meta strong {
  color: #1e293b;
  font-weight: 600;
}

.report-meta .meta-highlight-tag {
  background: #ecfdf5;
  color: #059669;
  border-color: #a7f3d0;
}

.report-meta .meta-highlight-tag strong {
  color: #047857;
}

/* 切片翻页操作条 */
.slice-pagination-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
  padding: 4px 10px;
  background: #f1f5f9;
  border-radius: 6px;
  border: 1px solid #e2e8f0;
}

.slice-page-indicator {
  font-size: 11.5px;
  color: #475569;
  font-weight: 600;
  font-family: monospace;
}

.slice-page-actions {
  display: flex;
  gap: 6px;
}

.defect-type-pill {
  font-size: 11px !important;
  border-radius: 12px !important;
  padding: 0 8px !important;
  height: 22px !important;
  line-height: 20px !important;
}

.status-ng-badge {
  display: inline-block;
  color: #dc2626;
  font-weight: 800;
  font-size: 12px;
  background: #fef2f2;
  padding: 2px 8px;
  border-radius: 4px;
  border: 1px solid #fecaca;
}

/* 工业检测单严格样式 */
.expert-report-dialog :deep(.el-dialog) {
  border-radius: 4px;
  box-shadow: 0 10px 30px rgba(0,0,0,0.3);
}
.expert-report-dialog :deep(.el-dialog__header) {
  background: #f5f7fa;
  border-bottom: 2px solid #333;
  padding: 15px 20px;
}
.expert-report-dialog :deep(.el-dialog__body) {
  padding: 20px;
  background: #fff;
}
.industrial-report-paper {
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
  color: #000;
  max-width: 100%;
  margin: 0 auto;
  padding: 10px;
  font-size: 23px;
}
.industrial-header {
  text-align: center;
  position: relative;
  border-bottom: 4px solid #000;
  padding-bottom: 20px;
  margin-bottom: 35px;
}
.header-logo {
  position: absolute;
  left: 0;
  top: 0;
  font-size: 25px;
  font-weight: bold;
  border: 3px solid #000;
  padding: 8px 16px;
  letter-spacing: 2px;
}
.header-title {
  font-size: 39px;
  font-weight: bold;
  margin: 0 0 15px 0;
  letter-spacing: 6px;
}
.header-code {
  position: absolute;
  right: 0;
  bottom: 20px;
  font-size: 23px;
  font-family: monospace;
}
.industrial-meta-table {
  width: 100%;
  border-collapse: collapse;
  margin-bottom: 35px;
  font-size: 23px;
}
.industrial-meta-table td {
  border: 2px solid #000;
  padding: 15px 20px;
}
.meta-label {
  background: #f0f0f0;
  font-weight: bold;
  width: 15%;
  text-align: center;
}
.meta-value {
  width: 20%;
}
.industrial-section {
  margin-bottom: 35px;
}
.section-title {
  font-size: 25px;
  font-weight: bold;
  margin-bottom: 20px;
  border-left: 8px solid #000;
  padding-left: 15px;
  line-height: 1.2;
}
.industrial-kpi-row {
  display: flex;
  border: 3px solid #000;
}
.kpi-item {
  flex: 1;
  border-right: 2px solid #000;
  text-align: center;
  padding: 20px 15px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
}
.kpi-item:last-child {
  border-right: none;
  flex: 2;
}
.kpi-title {
  font-size: 22px;
  color: #333;
  margin-bottom: 12px;
}
.kpi-value {
  font-size: 29px;
  font-weight: bold;
}
.kpi-value.text-action {
  font-size: 22px;
  line-height: 1.6;
  text-align: left;
}
.split-section {
  display: flex;
  gap: 35px;
  flex-direction: column;
}
.split-left, .split-right {
  width: 100%;
}
.img-frame {
  border: 3px solid #000;
  height: 400px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #eee;
  position: relative;
}
.img-frame img {
  max-width: 100%;
  max-height: 100%;
  width: 100%;
  height: 100%;
  object-fit: contain;
}
.img-ctrl {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 15px;
  font-size: 22px;
}
.industrial-ai-table {
  width: 100%;
  border-collapse: collapse;
}
.industrial-ai-table th, .industrial-ai-table td {
  border: 2px solid #000;
  padding: 20px;
  font-size: 23px;
  line-height: 1.6;
}
.industrial-ai-table th {
  background: #f0f0f0;
  text-align: center;
  width: 25%;
}
.industrial-detail-table {
  width: 100%;
  border-collapse: collapse;
  border: 3px solid #000;
  font-size: 22px;
}
.industrial-detail-table th, .industrial-detail-table td {
  border: 2px solid #000;
  padding: 15px;
  line-height: 1.5;
}
.industrial-detail-table th {
  background: #f0f0f0;
}
.industrial-footer {
  display: flex;
  justify-content: flex-end;
  gap: 70px;
  margin-top: 70px;
  font-size: 24px;
  font-weight: bold;
}
.sign-block .line {
  display: inline-block;
  width: 200px;
  border-bottom: 2px solid #000;
  font-size: 23px !important;
}
.industrial-remark {
  margin-top: 35px;
  font-size: 21px;
  color: #666;
}
.text-ng { color: #d32f2f !important; font-weight: bold; }
.text-ok { color: #2e7d32 !important; font-weight: bold; }
.text-action { color: #c62828 !important; font-weight: bold; font-size: 16px; }
.font-bold { font-weight: bold; }
.no-img { color: #999; }


/* 7×7 工业图谱高密度网格与卡片样式 */
.gallery-card {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.gallery-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 14px;
}

.header-left-title {
  display: flex;
  align-items: center;
  gap: 8px;
}

.header-main-title {
  font-size: 15px;
  font-weight: 700;
  color: #1e293b;
}

.text-blue { color: #2563eb !important; }
.text-danger { color: #dc2626 !important; }

.gallery-count-pill {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 4px;
  background: #eff6ff;
  color: #1d4ed8;
  border: 1px solid #bfdbfe;
}

.gallery-count-pill.danger {
  background: #fef2f2;
  color: #dc2626;
  border-color: #fecaca;
}

.header-right-meta {
  display: flex;
  align-items: center;
  gap: 6px;
}

.gallery-status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  display: inline-block;
}

.gallery-status-dot.blue { background: #3b82f6; box-shadow: 0 0 6px rgba(59, 130, 246, 0.6); }
.gallery-status-dot.red { background: #ef4444; box-shadow: 0 0 6px rgba(239, 68, 68, 0.6); }

.gallery-meta-text {
  font-size: 11.5px;
  color: #64748b;
  font-weight: 500;
}

.gallery-grid-container {
  height: 330px;
  max-height: 330px;
  overflow-y: auto;
  padding: 8px;
  background: #f8fafc;
  border-radius: 0 0 12px 12px;
  box-sizing: border-box;
}

/* 强制 4行7列（每行 7 张，共 4 行）严格等宽对齐 */
.industrial-image-grid {
  display: grid !important;
  grid-template-columns: repeat(7, minmax(0, 1fr)) !important;
  gap: 6px !important;
  width: 100%;
  box-sizing: border-box;
}

.grid-img-cell {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  cursor: pointer;
  transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.04);
}

.grid-img-cell:hover {
  transform: translateY(-2px);
  border-color: #3b82f6;
  box-shadow: 0 4px 12px rgba(37, 99, 235, 0.18);
}

.grid-img-cell.border-danger {
  border-color: #fca5a5;
}
.grid-img-cell.border-warn {
  border-color: #fde68a;
}
.grid-img-cell.border-pass {
  border-color: #bbf7d0;
}

.img-thumb-box {
  position: relative;
  width: 100%;
  height: 52px;
  background: #090d16;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.thumb-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.3s ease;
}

.grid-img-cell:hover .thumb-img {
  transform: scale(1.08);
}

.cell-index-badge {
  position: absolute;
  top: 2px;
  left: 2px;
  font-size: 9px;
  font-weight: 700;
  padding: 1px 4px;
  border-radius: 3px;
  background: rgba(15, 23, 42, 0.75);
  color: #ffffff;
  backdrop-filter: blur(2px);
  line-height: 1.2;
}

.defect-num-pill {
  position: absolute;
  bottom: 2px;
  right: 2px;
  font-size: 8.5px;
  font-weight: 700;
  padding: 1px 4px;
  border-radius: 3px;
  line-height: 1.2;
}

.defect-num-pill.has-defect {
  background: rgba(220, 38, 38, 0.88);
  color: #ffffff;
}

.defect-num-pill.zero-defect {
  background: rgba(22, 163, 74, 0.88);
  color: #ffffff;
}

.cell-hover-mask {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  opacity: 0;
  transition: opacity 0.2s ease;
  color: #ffffff;
  font-size: 14px;
}

.grid-img-cell:hover .cell-hover-mask {
  opacity: 1;
}

.cell-meta-bar {
  padding: 2px 4px;
  background: #ffffff;
  border-top: 1px solid #f1f5f9;
  text-align: center;
}

.cell-filename {
  font-size: 9.5px;
  color: #475569;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, monospace;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  display: block;
}

.no-image-gallery {
  height: 200px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #94a3b8;
  gap: 8px;
  font-size: 12px;
}

/* 工件切片弹窗检视（左图右表双栏结构） */
.preview-modal-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.preview-modal-body.dual-pane {
  display: grid;
  grid-template-columns: 340px minmax(0, 1fr);
  gap: 20px;
  align-items: stretch;
}

.preview-left-pane {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.preview-img-box {
  width: 100%;
  height: 280px;
  background: #090d16;
  border-radius: 8px;
  border: 1px solid #cbd5e1;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.preview-enlarged-img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.preview-info-panel {
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 10px 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.preview-info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12.5px;
}

.p-label {
  color: #64748b;
  font-weight: 600;
}

.p-value {
  color: #1e293b;
  font-weight: 600;
}

.preview-right-pane {
  display: flex;
  flex-direction: column;
  gap: 10px;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 12px 14px;
  min-width: 0;
  width: 100%;
  box-sizing: border-box;
}

.defect-pane-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid #eef2f6;
  padding-bottom: 8px;
}

.pane-title-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
}

.pane-icon {
  font-size: 16px;
}

.pane-title-text {
  font-size: 14.5px;
  font-weight: 700;
  color: #0f172a;
}

.pane-subtitle {
  font-size: 11px;
  color: #94a3b8;
}

.defect-table-wrapper {
  width: 100%;
  overflow: hidden;
  border-radius: 6px;
}

.defect-details-table {
  width: 100%;
}

.defect-details-table :deep(th.el-table__cell) {
  background-color: #f1f5f9 !important;
  color: #475569 !important;
  font-weight: 700 !important;
  font-size: 12px !important;
  padding: 6px 0 !important;
}

.defect-details-table :deep(td.el-table__cell) {
  padding: 6px 0 !important;
  font-size: 12px !important;
}

.defect-name-text {
  font-weight: 600;
  color: #1e293b;
}

.coord-tag, .size-text {
  font-size: 11px;
  color: #475569;
}

.suggestion-snippet {
  font-size: 11.5px;
  color: #64748b;
}

.total-defects-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-radius: 6px;
  padding: 8px 12px;
}

.total-label {
  font-size: 12.5px;
  font-weight: 600;
  color: #991b1b;
}

.total-value {
  font-size: 15px;
  font-weight: 800;
  color: #dc2626;
}

/* 打印与导出 PDF 专属样式 */
@media print {
  body * {
    visibility: hidden;
  }
  #expert-report-printable,
  #expert-report-printable * {
    visibility: visible;
  }
  #expert-report-printable {
    position: absolute;
    left: 0;
    top: 0;
    width: 100% !important;
    padding: 0 !important;
    margin: 0 !important;
    background: #ffffff !important;
  }
}
/* 缺陷存证上链 */
.chain-head-right {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 4px 16px;
  min-width: 0;
}

.chain-metric {
  display: flex;
  align-items: baseline;
  gap: 6px;
  white-space: nowrap;
}

.chain-metric-label {
  color: #909399;
  font-size: 12px;
}

.chain-metric-value {
  color: #303133;
  font-size: 15px;
  font-weight: 700;
  transition: color 0.3s ease;
}

.chain-metric-value.is-rising {
  color: #409EFF;
}

.chain-mono {
  font-family: "JetBrains Mono", "SFMono-Regular", Consolas, "Liberation Mono", monospace;
  font-variant-numeric: tabular-nums;
}

.chain-table {
  width: 100%;
}

.chain-panel {
  margin-bottom: 14px;
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  background: linear-gradient(180deg, #f7fbff 0%, #ffffff 55%);
  overflow: hidden;
}

.chain-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 10px 14px;
  border-bottom: 1px solid #ebeef5;
}

.chain-head-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.chain-head-icon {
  color: #409EFF;
  font-size: 16px;
}

.chain-head-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.chain-head-sub {
  font-size: 12px;
  color: #909399;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.chain-no {
  color: #303133;
  font-weight: 600;
}

.chain-category {
  color: #606266;
}

.chain-thumb {
  display: block;
  width: 56px;
  height: 42px;
  margin: 0 auto;
  object-fit: cover;
  border: 1px solid #ebeef5;
  border-radius: 4px;
}

.state-flag {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 10px;
  font-size: 12px;
  line-height: 18px;
}

.state-flag.is-auto {
  color: #909399;
  background: #f4f4f5;
}

.state-flag.is-wait {
  color: #E6A23C;
  background: #fdf6ec;
}

.state-flag.is-done {
  color: #67C23A;
  background: #f0f9eb;
}

.state-flag.is-on {
  color: #409EFF;
  background: #ecf5ff;
}

.state-flag.is-off {
  color: #909399;
  background: #f4f4f5;
}

.chain-height {
  color: #409EFF;
  font-weight: 600;
}

.chain-tx {
  color: #909399;
  font-size: 12px;
}

.chain-done {
  color: #67C23A;
  font-size: 12px;
}

.stats-header-container {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  min-width: 0;
  overflow: hidden;
}
</style>