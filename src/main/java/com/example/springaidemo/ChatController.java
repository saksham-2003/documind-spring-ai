package com.example.springaidemo;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.converter.ListOutputConverter;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.ollama.api.OllamaModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ChatController {


//    private OpenAiChatModel chatModel;
    @Autowired
    private OllamaChatModel chatModel;

    @GetMapping("/chat1")
    public String chat1(@RequestParam String message) {
        return chatModel.call(message);
    }


    private ChatClient chatClient;

    public ChatController(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

//    public ChatController(ChatClient.Builder builder) {
//        this.chatClient = builder.build();
//    }

    @GetMapping("/chat2")
    public String chat2(@RequestParam String message) {

//        return chatClient
//                .prompt(message)
//                .call()
//                .content();

        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }

    @GetMapping("/chat3")
    public String chat3(@RequestParam String topic) {
        return chatClient.prompt()
                .system("You are a funny teacher. provide output in 2 lines")
                .user("Explain " + topic)
                .call()
                .content();
    }

    @GetMapping("/chat4")
    public String chat4(@RequestParam String genre) {

        String format = """
                I want to watch the movie with this genre: {genre}
                Suggest 1 specific movie in this format : Movie name - rating - duration
                """;

        PromptTemplate promptTemplate = new PromptTemplate(format);
        Prompt prompt = promptTemplate.create(Map.of("genre", genre));

        return chatClient
                .prompt(prompt)
                .call()
                .content();
    }

    @GetMapping("/chat5")
    public ResponseEntity<String> chat5(@RequestParam String message) {

//        ChatResponse chatResponse = chatClient.prompt(message).call().chatResponse();
//        System.out.println(chatResponse.getMetadata().getModel());
//
//        String response = chatResponse
//                .getResult()
//                .getOutput()
//                .getText();
//        return ResponseEntity.ok(response);

        ChatResponse response = chatModel.call(
                new Prompt(message
//                        ,OllamaChatOptions.builder()
//                                .model(OllamaModel.QWEN2_5_VL)
//                                .temperature(0.4)
//                                .build()
                ));
        return ResponseEntity.ok(response.getResult().getOutput().getText());
    }

    ChatMemory memory = MessageWindowChatMemory.builder()
            .maxMessages(10)
            .build();

//    ChatMemoryRepository repository = new InMemoryChatMemoryRepository();
//    JdbcChatMemoryRepository chatMemoryRepository;
//    ChatMemory chatMemory = MessageWindowChatMemory.builder()
//            .chatMemoryRepository(chatMemoryRepository)
//            .maxMessages(10)
//            .build();

    public ChatController(ChatClient.Builder builder) {
        this.chatClient = builder
                .defaultAdvisors(
                        MessageChatMemoryAdvisor
                                .builder(memory)
                                .build()
                )
                .build();
    }

    @GetMapping("/chat6")
    public String chat6(@RequestParam String message,@RequestParam int sessionId) {
        return chatClient.prompt()
                .user(message)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                .call()
                .content();
    }

    @Autowired
    EmbeddingModel embeddingModel;

    @GetMapping("/chat7/embedding")
    public float[] chat7(@RequestParam String text) {
        return embeddingModel.embed(text);
    }

    @GetMapping("/chat8/similarity-search")
    public Map<String, Object> calculateManualSimilarity(
            @RequestParam String text1,
            @RequestParam String text2) {

        float[] vectorA = embeddingModel.embed(text1);
        float[] vectorB = embeddingModel.embed(text2);

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < vectorA.length; i++) {
            dotProduct += vectorA[i] * vectorB[i];
            normA += vectorA[i] * vectorA[i];
            normB += vectorB[i] * vectorB[i];
        }

        double similarityScore = 0.0;
        if (normA > 0 && normB > 0) {
            similarityScore = dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
        }

        return Map.of(
                "text1", text1,
                "text2", text2,
                "manualSimilarityScore", similarityScore,
                "vectorDimensions", vectorA.length
        );
    }

    @Autowired
    private VectorStore vectorStore;

    @GetMapping("/chat9/product")
    public List<Document> getProducts(@RequestParam String search) {
//        return vectorStore.similaritySearch(search);
        return vectorStore.similaritySearch(SearchRequest.builder().query(search).topK(2).build());
    }

    @GetMapping("/chat10/rag")
    public String getAnswerUsingRag(@RequestParam String query) {
        return chatClient
                .prompt(query)
                .advisors(QuestionAnswerAdvisor.builder(vectorStore).build())
                .call()
                .content();
    }

    @GetMapping("/chat11/describe-image")
    public String describe(
            @RequestParam(defaultValue = "Describe this image in detail") String query
    ) {
        Resource imageResource = new ClassPathResource("download.jpg");

        return chatClient.prompt()
                .user(u -> u.text(query)
                        .media(MimeTypeUtils.IMAGE_JPEG, imageResource))
                .call()
                .content();
    }

    @GetMapping("/chat12/movies")
    public List<String> getMovies(@RequestParam String name) {

        List<String> movies = chatClient.prompt()
                .user(u -> u.text("List top 5 movies of {name}")
                        .param("name", name))
                .call()
                .entity(new ListOutputConverter(new DefaultConversionService()));
        return movies;

    }

    @GetMapping("/chat13/movie")
    public Movie getMovieData(@RequestParam String name){

        Movie movie = chatClient.prompt()
                .user(u -> u.text("Get me the best movie of {name}")
                        .param("name", name))
                .call()
                .entity(new BeanOutputConverter<Movie>(Movie.class));

        return movie;
    }
}