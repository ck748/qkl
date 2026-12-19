package com.ggbond.defectdetection.chain.consortiumchain.model.bo;

import java.lang.Object;
import java.lang.String;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HalfShaftQualityRecordQualifiedShaftInputBO {
  private String sn;

  private String qualityResult;

  private BigInteger defectCount;

  private String inspectionTime;

  private String inspector;

  private String imageName;

  private String imageSha256;

  private byte[] privateChainHash;

  private String privateTxHash;

  private BigInteger privateBlockNumber;

  public List<Object> toArgs() {
    List args = new ArrayList();
    args.add(sn);
    args.add(qualityResult);
    args.add(defectCount);
    args.add(inspectionTime);
    args.add(inspector);
    args.add(imageName);
    args.add(imageSha256);
    args.add(privateChainHash);
    args.add(privateTxHash);
    args.add(privateBlockNumber);
    return args;
  }
}
