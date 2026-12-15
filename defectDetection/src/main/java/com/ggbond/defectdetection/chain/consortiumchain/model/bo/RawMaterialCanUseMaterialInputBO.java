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
public class RawMaterialCanUseMaterialInputBO {
  private String sn;

  private BigInteger quantity;

  public List<Object> toArgs() {
    List args = new ArrayList();
    args.add(sn);
    args.add(quantity);
    return args;
  }
}
