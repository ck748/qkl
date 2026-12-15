// SPDX-License-Identifier: MIT
pragma solidity ^0.6.0;
pragma experimental ABIEncoderV2;

contract RawMaterial {
    struct MaterialBatch {
        string manufacturer;     // 原材料厂商
        string shaftBatch;       // 半轴批次
        string sn;               // 型号（SN）
        uint256 totalQuantity;   // 总数量
        string destination;      // 目标地点
        uint256 usedQuantity;    // 已使用数量
        uint256 remainingQuantity; // 剩余数量
        uint256 createTime;      // 创建时间
    }
    
    // 存储批次数据
    mapping(string => MaterialBatch) private _batchData;
    
    // 根据SN查询对应的批次列表（支持多个批次）
    mapping(string => string[]) private _snToBatches;
    
    // 批次列表
    string[] private _batchList;
    
    // 批次存在性检查
    mapping(string => bool) private _batchExists;
    
    // 事件
    event BatchCreated(string indexed batchId, string manufacturer, string sn, uint256 totalQuantity, string destination);
    event BatchUsed(string indexed batchId, string sn, uint256 usedQuantity, uint256 remainingQuantity);
    event BatchUsageComplete(string indexed batchId, string sn, uint256 totalUsed);
    
    // 创建原材料批次
    function createMaterialBatch(
        string memory batchId,
        string memory manufacturer,
        string memory shaftBatch,
        string memory sn,
        uint256 totalQuantity,
        string memory destination
    ) public {
        require(totalQuantity > 0, "Quantity must be greater than 0");
        require(bytes(batchId).length > 0, "Batch ID cannot be empty");
        require(!_batchExists[batchId], "Batch already exists");
        
        _batchData[batchId] = MaterialBatch({
            manufacturer: manufacturer,
            shaftBatch: shaftBatch,
            sn: sn,
            totalQuantity: totalQuantity,
            destination: destination,
            usedQuantity: 0,
            remainingQuantity: totalQuantity,
            createTime: block.timestamp
        });
        
        // 将批次ID添加到SN对应的批次列表中
        _snToBatches[sn].push(batchId);
        _batchList.push(batchId);
        _batchExists[batchId] = true;
        
        emit BatchCreated(batchId, manufacturer, sn, totalQuantity, destination);
    }
    
    // 使用原材料（同一批次可多次调用）
    function useMaterial(string memory sn, uint256 quantity) public returns (bool) {
        string[] storage batchIds = _snToBatches[sn];
        require(batchIds.length > 0, "SN not found in any batch");
        
        uint256 remainingQuantity = quantity;
        bool usedAny = false;
        
        // 按照批次创建时间先后顺序使用（先创建的先用）
        for (uint256 i = 0; i < batchIds.length && remainingQuantity > 0; i++) {
            string memory batchId = batchIds[i];
            MaterialBatch storage batch = _batchData[batchId];
            
            if (batch.remainingQuantity > 0) {
                uint256 useAmount = remainingQuantity;
                if (useAmount > batch.remainingQuantity) {
                    useAmount = batch.remainingQuantity;
                }
                
                batch.usedQuantity += useAmount;
                batch.remainingQuantity -= useAmount;
                remainingQuantity -= useAmount;
                usedAny = true;
                
                emit BatchUsed(batchId, sn, useAmount, batch.remainingQuantity);
                
                // 如果批次完全用完，触发完成事件
                if (batch.remainingQuantity == 0) {
                    emit BatchUsageComplete(batchId, sn, batch.usedQuantity);
                }
            }
        }
        
        require(usedAny, "No material available in any batch");
        
        // 如果还有剩余需求，不报错，允许部分使用
        if (remainingQuantity > 0) {
            // 返回true表示部分使用成功
            return true;
        }
        
        return true;
    }
    
    // 指定具体批次使用原材料（支持同一批次多次调用）
    function useMaterialByBatch(string memory batchId, uint256 quantity) public returns (bool) {
        require(_batchExists[batchId], "Batch does not exist");
        
        MaterialBatch storage batch = _batchData[batchId];
        require(batch.remainingQuantity >= quantity, "Insufficient material in this batch");
        
        batch.usedQuantity += quantity;
        batch.remainingQuantity -= quantity;
        
        emit BatchUsed(batchId, batch.sn, quantity, batch.remainingQuantity);
        
        // 如果批次完全用完，触发完成事件
        if (batch.remainingQuantity == 0) {
            emit BatchUsageComplete(batchId, batch.sn, batch.usedQuantity);
        }
        
        return true;
    }
    
    // 检查特定批次是否有足够原材料
    function canUseMaterialFromBatch(string memory batchId, uint256 quantity) public view returns (bool) {
        if (!_batchExists[batchId]) {
            return false;
        }
        
        MaterialBatch memory batch = _batchData[batchId];
        return batch.remainingQuantity >= quantity;
    }
    
    // 检查特定SN是否有足够原材料（跨所有批次）
    function canUseMaterial(string memory sn, uint256 quantity) public view returns (bool) {
        string[] storage batchIds = _snToBatches[sn];
        if (batchIds.length == 0) {
            return false;
        }
        
        uint256 totalAvailable = 0;
        for (uint256 i = 0; i < batchIds.length; i++) {
            MaterialBatch memory batch = _batchData[batchIds[i]];
            totalAvailable += batch.remainingQuantity;
        }
        
        return totalAvailable >= quantity;
    }
    
    // 获取批次信息（通过批次ID）
    function getBatchInfo(string memory batchId) public view returns (
        string memory manufacturer,
        string memory shaftBatch,
        string memory sn,
        uint256 totalQuantity,
        string memory destination,
        uint256 usedQuantity,
        uint256 remainingQuantity,
        uint256 createTime
    ) {
        require(_batchExists[batchId], "Batch does not exist");
        
        MaterialBatch memory batch = _batchData[batchId];
        return (
            batch.manufacturer,
            batch.shaftBatch,
            batch.sn,
            batch.totalQuantity,
            batch.destination,
            batch.usedQuantity,
            batch.remainingQuantity,
            batch.createTime
        );
    }
    
    // 获取SN对应的所有批次信息
    function getBatchInfoBySN(string memory sn) public view returns (
        string[] memory batchIds,
        string[] memory manufacturers,
        string[] memory shaftBatches,
        uint256[] memory totalQuantities,
        string[] memory destinations,
        uint256[] memory usedQuantities,
        uint256[] memory remainingQuantities
    ) {
        batchIds = _snToBatches[sn];
        uint256 count = batchIds.length;
        require(count > 0, "SN not found in any batch");
        
        manufacturers = new string[](count);
        shaftBatches = new string[](count);
        totalQuantities = new uint256[](count);
        destinations = new string[](count);
        usedQuantities = new uint256[](count);
        remainingQuantities = new uint256[](count);
        
        for (uint256 i = 0; i < count; i++) {
            MaterialBatch memory batch = _batchData[batchIds[i]];
            manufacturers[i] = batch.manufacturer;
            shaftBatches[i] = batch.shaftBatch;
            totalQuantities[i] = batch.totalQuantity;
            destinations[i] = batch.destination;
            usedQuantities[i] = batch.usedQuantity;
            remainingQuantities[i] = batch.remainingQuantity;
        }
        
        return (batchIds, manufacturers, shaftBatches, totalQuantities, destinations, usedQuantities, remainingQuantities);
    }
    
    // 检查批次是否存在
    function batchExists(string memory batchId) public view returns (bool) {
        return _batchExists[batchId];
    }
    
    // 检查SN是否存在
    function snExists(string memory sn) public view returns (bool) {
        return _snToBatches[sn].length > 0;
    }
    
    // 获取所有批次ID
    function getAllBatchIds() public view returns (string[] memory) {
        return _batchList;
    }
    
    // 获取批次数量
    function getBatchCount() public view returns (uint256) {
        return _batchList.length;
    }
    
    // 获取批次信息（按索引）
    function getBatchByIndex(uint256 index) public view returns (
        string memory batchId,
        string memory manufacturer,
        string memory shaftBatch,
        string memory sn,
        uint256 totalQuantity,
        uint256 usedQuantity,
        uint256 remainingQuantity
    ) {
        require(index < _batchList.length, "Index out of bounds");
        
        batchId = _batchList[index];
        MaterialBatch memory batch = _batchData[batchId];
        return (
            batchId,
            batch.manufacturer,
            batch.shaftBatch,
            batch.sn,
            batch.totalQuantity,
            batch.usedQuantity,
            batch.remainingQuantity
        );
    }
    
    // 获取SN对应的批次ID列表
    function getBatchIdsBySN(string memory sn) public view returns (string[] memory) {
        return _snToBatches[sn];
    }
    
    // 获取SN对应的总剩余数量（跨所有批次）
    function getTotalRemainingBySN(string memory sn) public view returns (uint256) {
        string[] storage batchIds = _snToBatches[sn];
        uint256 total = 0;
        
        for (uint256 i = 0; i < batchIds.length; i++) {
            MaterialBatch memory batch = _batchData[batchIds[i]];
            total += batch.remainingQuantity;
        }
        
        return total;
    }
}