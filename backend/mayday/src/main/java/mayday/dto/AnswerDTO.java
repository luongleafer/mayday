package mayday.dto;

import lombok.Getter;
import lombok.Setter;
import mayday.entities.qa.Answer;
import org.springframework.stereotype.Service;

import java.util.List;

@Getter
@Setter
public class AnswerDTO {
    List<Answer> answers;
}
