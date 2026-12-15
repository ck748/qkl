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
public class WorkshopTwoMarkAsScrapWithReasonInputBO {
  private String sn;

  private String reason;

  public List<Object> toArgs() {
    List args = new ArrayList();
    args.add(sn);
    args.add(reason);
    return args;
  }
}
