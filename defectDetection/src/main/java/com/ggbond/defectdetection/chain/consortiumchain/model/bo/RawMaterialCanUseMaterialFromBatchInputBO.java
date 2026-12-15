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
public class RawMaterialCanUseMaterialFromBatchInputBO {
  private String batchId;

  private BigInteger quantity;

  public List<Object> toArgs() {
    List args = new ArrayList();
    args.add(batchId);
    args.add(quantity);
    return args;
  }
}
