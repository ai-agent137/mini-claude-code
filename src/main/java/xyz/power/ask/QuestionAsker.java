package xyz.power.ask;


import java.util.List;

public interface QuestionAsker {
    List<Answer> askQuestion(List<Question> questions);
}
