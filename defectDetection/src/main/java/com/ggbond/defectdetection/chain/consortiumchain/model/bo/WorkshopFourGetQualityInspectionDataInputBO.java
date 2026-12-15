package com.ggbond.defectdetection.chain.consortiumchain.model.bo;

import java.lang.Object;
import java.lang.String;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkshopFourGetQualityInspectionDataInputBO {
  private String sn;

  public List<Object> toArgs() {
    List args = new ArrayList();
    args.add(sn);
    return args;
  }
}
