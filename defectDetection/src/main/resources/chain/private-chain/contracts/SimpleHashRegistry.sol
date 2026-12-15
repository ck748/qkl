// SPDX-License-Identifier: MIT
pragma solidity ^0.6.0;
pragma experimental ABIEncoderV2;

contract SimpleHashRegistry {
    
    struct HashRecord {
        bytes32 fileHash;        
        address uploader;
        uint256 timestamp;
        uint256 blockId;       
        bytes32 transactionHash;  
    }
    
    // 映射使用 bytes32 作为键
    mapping(bytes32 => HashRecord[]) private recordsByHash;
    mapping(address => bytes32[]) private userRecords;
    mapping(bytes32 => uint256) private hashRecordCounts;
    
    event HashStored(
        bytes32 indexed fileHash,   
        address indexed uploader,
        uint256 timestamp,
        uint256 blockId,
        bytes32 transactionHash,
        uint256 recordIndex
    );
    
    // 存储哈希
    function storeHash(bytes32 fileHash) public {
        require(fileHash != 0, "Hash cannot be zero");
        
        uint256 recordIndex = hashRecordCounts[fileHash];
        
        // 基于区块信息和发送者生成交易哈希
        bytes32 generatedTxHash = keccak256(abi.encodePacked(
            fileHash,
            msg.sender,
            block.timestamp,
            block.number,
            recordIndex,
            block.difficulty  
        ));
        
        recordsByHash[fileHash].push(HashRecord({
            fileHash: fileHash,
            uploader: msg.sender,
            timestamp: block.timestamp,
            blockId: block.number,
            transactionHash: generatedTxHash
        }));
        
        hashRecordCounts[fileHash]++;
        userRecords[msg.sender].push(fileHash);
        
        // 发出事件
        emit HashStored(
            fileHash,
            msg.sender,
            block.timestamp,
            block.number,
            generatedTxHash,
            recordIndex
        );
    }
    
    // 验证哈希是否存在并返回区块ID
    function verifyHashAndGetBlockId(bytes32 fileHash) 
        public 
        view 
        returns (
            bool exists,
            uint256 blockId,
            uint256 timestamp,
            address uploader,
            uint256 totalStores,
            bytes32 transactionHash,
            address contractAddress,
            uint256 gasPrice
        ) 
    {
        uint256 count = hashRecordCounts[fileHash];
        
        if (count == 0) {
            return (false, 0, 0, address(0), 0, bytes32(0), address(0), 0);
        } else {
            HashRecord memory record = recordsByHash[fileHash][count - 1];
            
            uint256 estimatedGasPrice = tx.gasprice;
            
            return (
                true, 
                record.blockId, 
                record.timestamp, 
                record.uploader, 
                count,
                record.transactionHash,
                address(this),
                estimatedGasPrice
            );
        }
    }
    
    // 获取完整的哈希记录
    function getHashRecord(bytes32 fileHash)
        public 
        view 
        returns (
            bool exists,
            bytes32 hash,
            address uploader,
            uint256 timestamp,
            uint256 blockId,
            bytes32 transactionHash,
            address contractAddress,
            uint256 totalStores,
            uint256 latestIndex
        )
    {
        uint256 count = hashRecordCounts[fileHash];
        
        if (count == 0) {
            return (false, bytes32(0), address(0), 0, 0, bytes32(0), address(0), 0, 0);
        } else {
            HashRecord memory record = recordsByHash[fileHash][count - 1]; 
            
            return (
                true, 
                record.fileHash,
                record.uploader,
                record.timestamp,
                record.blockId,
                record.transactionHash,
                address(this),
                count,
                count - 1
            );
        }
    }
}