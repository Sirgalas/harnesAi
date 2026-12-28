package ru.sergalas.harnes;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import ru.sergalas.harnes.agent.Agent;

@Component
@Profile("!test")
public class DemoRunner implements CommandLineRunner {
    private final Agent agent;

    public DemoRunner(Agent agent) {
        this.agent = agent;
    }

    @Override
    public void run(String... args) {
        System.out.println(agent.run("В классе TargetPractice не реализован метод packageOf. Найди файл, прочитай его и реализуй этот метод."));
        System.out.println(agent.run("""
                Заведи в пакете ru.sergalas.harnes.demo новый класс SourceLocation с двумя полями:
                packageName — имя пакета, className — имя класса без расширения.
                Затем поменяй сам метод packageOf в классе TargetPractice так, чтобы он возвращал
                SourceLocation вместо строки. Второй метод не заводи,
                меняй существующий."""));
    }
}
