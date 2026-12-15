package com.ggbond.defectdetection.chain.privatechain.model.bo;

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
public class WorkshopThreeRecordInspectionInputBO {
  private String sn;

  private String defectLevel;

  private String defectPosition;

  private String inspector;

  public List<Object> toArgs() {
    List args = new ArrayList();
    args.add(sn);
    args.add(defectLevel);
    args.add(defectPosition);
    args.add(inspector);
    return args;
  }
}
