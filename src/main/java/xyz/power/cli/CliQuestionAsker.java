package xyz.power.cli;

import xyz.power.agent.CancelToken;
import xyz.power.ask.Answer;
import xyz.power.ask.Question;
import xyz.power.ask.QuestionAsker;

import java.util.ArrayList;
import java.util.List;

public class CliQuestionAsker implements QuestionAsker {
    private final CardPrompter prompter;
    private final CancelToken cancelToken;
    public CliQuestionAsker(CardPrompter prompter, CancelToken cancelToken) {
        this.prompter = prompter;
        this.cancelToken = cancelToken;
    }
    @Override
    public List<Answer> askQuestion(List<Question> questions) {
        List<Answer> answers = new ArrayList<>();
        for (Question q : questions) {
            List<String> labels = new ArrayList<>();
            for (Question.Option o: q.options()) {
                String desc = (o.description() == null || o.description().isBlank())
                        ? "" : " - " + o.description();
                labels.add(o.label() + desc);
            }
            int otherIndex = labels.size();
            labels.add("其他（我来补充）");

            List<String> preview = List.of(q.question());
            String title = "选择：" + q.header();
            if(q.multiSelect()) {
                List<Integer> chosen = prompter.multiSelect(preview, title, labels);
                if (chosen == null) {
                    cancelToken.cancel();
                    return answers;
                }
                List<String> picks = new ArrayList<>();
                for (int i : chosen) {
                    if (i == otherIndex) {
                        String other = prompter.readLine("  补充说明> ");
                        if (other != null && !other.isBlank()) {
                            picks.add(other.strip());
                        }
                    } else {
                        picks.add(q.options().get(i).label());
                    }
                }
                answers.add(new Answer(q.header(), q.question(), picks));

            }else {
                int idx = prompter.select(preview, title, labels);
                if (idx < 0) {             // Ctrl-C：取消任务
                    cancelToken.cancel();
                    return answers;
                }
                String pick;
                if (idx == otherIndex) {
                    String other = prompter.readLine("  补充说明> ");
                    pick = (other == null || other.isBlank()) ? "（未补充）" : other.strip();
                } else {
                    pick = q.options().get(idx).label();
                }
                answers.add(new Answer(q.header(), q.question(), List.of(pick)));
            }

        }
        return answers;
    }
}
