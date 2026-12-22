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
        System.out.println(agent.run("Найди ToolRegistry где он находиться и за что отвечает"));
        System.out.println(agent.run("А кто слушает ToolCallFinished? Найди файл "));
    }
}
