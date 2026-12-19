// SPDX-License-Identifier: MIT
pragma solidity ^0.6.0;
pragma experimental ABIEncoderV2;

/**
 * 联盟链：合格半轴质检存证
 *
 * 只接收「检测合格」的半轴，保存半轴编号 + 质检信息，并记录该条数据在私有链上的
 * 存证哈希、交易哈希与区块高度，用于跨链溯源。缺陷件不上联盟链，由合约强制
 * defectCount == 0。
 */
contract HalfShaftQuality {

    struct QualityRecord {
        string sn;                    // 半轴编号
        string qualityResult;         // 质检结论
        uint256 defectCount;          // 缺陷数量（恒为 0）
        string inspectionTime;        // 检测时间
        string inspector;             // 质检员
        string imageName;             // 检测图片名
        string imageSha256;           // 检测图片 SHA-256
        bytes32 privateChainHash;     // 私有链存证哈希
        string privateTxHash;         // 私有链交易哈希
        uint256 privateBlockNumber;   // 私有链区块高度
        address syncer;               // 同步账户
        uint256 syncTime;             // 同步时间
        bool exists;                  // 是否已同步
    }

    mapping(string => QualityRecord) private _records;
    string[] private _snList;
    uint256 private _totalSynced;

    event QualifiedShaftSynced(
        string sn,
        bytes32 privateChainHash,
        uint256 privateBlockNumber,
        string inspectionTime
    );

    /**
     * 同步一条合格半轴的质检信息
     */
    function recordQualifiedShaft(
        string memory sn,
        string memory qualityResult,
        uint256 defectCount,
        string memory inspectionTime,
        string memory inspector,
        string memory imageName,
        string memory imageSha256,
        bytes32 privateChainHash,
        string memory privateTxHash,
        uint256 privateBlockNumber
    ) public {
        require(bytes(sn).length > 0, "SN required");
        require(defectCount == 0, "Only qualified shafts");
        require(privateChainHash != 0, "Private chain hash required");
        require(privateBlockNumber > 0, "Private block number required");
        require(!_records[sn].exists, "Already synced");

        _records[sn] = QualityRecord({
            sn: sn,
            qualityResult: qualityResult,
            defectCount: defectCount,
            inspectionTime: inspectionTime,
            inspector: inspector,
            imageName: imageName,
            imageSha256: imageSha256,
            privateChainHash: privateChainHash,
            privateTxHash: privateTxHash,
            privateBlockNumber: privateBlockNumber,
            syncer: msg.sender,
            syncTime: block.timestamp,
            exists: true
        });

        _snList.push(sn);
        _totalSynced += 1;

        emit QualifiedShaftSynced(sn, privateChainHash, privateBlockNumber, inspectionTime);
    }

    function getQualityRecord(string memory sn) public view returns (QualityRecord memory) {
        return _records[sn];
    }

    function hasRecord(string memory sn) public view returns (bool) {
        return _records[sn].exists;
    }

    function getTotalSynced() public view returns (uint256) {
        return _totalSynced;
    }

    function getSnByIndex(uint256 index) public view returns (string memory) {
        require(index < _snList.length, "Index out of range");
        return _snList[index];
    }
}
