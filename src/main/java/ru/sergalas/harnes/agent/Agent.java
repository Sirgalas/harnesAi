package ru.sergalas.harnes.agent;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import ru.sergalas.harnes.context.ContextManager;
import ru.sergalas.harnes.event.AgentEvent;
import ru.sergalas.harnes.tools.ToolAdapter;
import ru.sergalas.harnes.tools.ToolRegistry;
import ru.sergalas.harnes.tools.ToolResult;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;


@Service
public class Agent {


    private final ApplicationEventPublisher publisher;
    private final ChatModel chatModel;
    private final ToolRegistry toolRegistry;
    private final ToolAdapter toolAdapter;
    private final AgentProperty agentProperty;
    private final ContextManager contextManager;
    private final Conversation conversation;

    public Agent(ApplicationEventPublisher publisher, ChatModel chatModel, ToolRegistry toolRegistry, ToolAdapter toolAdapter, AgentProperty agentProperty, ContextManager contextManager) {
        this.publisher = publisher;
        this.chatModel = chatModel;
        this.toolRegistry = toolRegistry;
        this.toolAdapter = toolAdapter;
        this.agentProperty = agentProperty;
        this.contextManager = contextManager;
        this.conversation = new Conversation(contextManager.systemPrompt());;
    }

    public Conversation getConversation() {
        return conversation;
    }

    public String getChatModel() {
        return chatModel.getOptions().getModel();
    }

    public String run(String userMessage) {
        Instant startTime = Instant.now();
        conversation.addUserMessage(userMessage);
        publisher.publishEvent(new AgentEvent.TurnStarted(userMessage));
        for(int iteration = 1; iteration <= agentProperty.maxTurns(); iteration++ ) {

            AssistantMessage assistantMessage = askModel();
            conversation.addAssistantMessage(assistantMessage);
            publisher.publishEvent(new AgentEvent.AgentSpoke(assistantMessage.getText()));

            if(!assistantMessage.hasToolCalls()){
                publisher.publishEvent(new AgentEvent.TurnEnded(Duration.between(startTime, Instant.now()), iteration));
                return assistantMessage.getText();
            }
            conversation.addToolResponse(executeAll(assistantMessage));
        }
        publisher.publishEvent(new AgentEvent.TurnLimitReached(agentProperty.maxTurns()));
        publisher.publishEvent(
            new AgentEvent.TurnEnded(
                Duration.between(startTime,Instant.now()),
                agentProperty.maxTurns()
            )
        );
        return "Достигнут предел в %d итераций — задача не завершена.".formatted(agentProperty.maxTurns());
    }

    private AssistantMessage askModel(){
        Prompt prompt = Prompt
                .builder()
                .messages(conversation.toPromptMessages())
                .chatOptions(toolOptions())
                .build();
        return chatModel.call(prompt).getResult().getOutput();
    }
    private ToolResponseMessage executeAll(AssistantMessage assistantMessage) {
        List<ToolResponseMessage.ToolResponse> toolResponses = new ArrayList<>();
        for(AssistantMessage.ToolCall toolCall : assistantMessage.getToolCalls()){
            ToolResult toolResult = toolRegistry.execute(toolCall.name(), toolCall.arguments());
            toolResponses.add(new ToolResponseMessage.ToolResponse(toolCall.id(),toolCall.name(), toolResult.content()));

        }
        return ToolResponseMessage.builder().responses(toolResponses).build();
    }

    private ChatOptions toolOptions() {
        return chatModel
                .getOptions()
                .mutate()
                .combineWith(
                    ToolCallingChatOptions
                        .builder()
                        .toolCallbacks(toolAdapter.toolCallbacks())
                )
                .build();
    }
}
