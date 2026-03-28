package platform.qa.git.entity.changes;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@Data
@EqualsAndHashCode
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChangesDetailResponse {
  private List<Messages> messages;
  private String changeId;
}
