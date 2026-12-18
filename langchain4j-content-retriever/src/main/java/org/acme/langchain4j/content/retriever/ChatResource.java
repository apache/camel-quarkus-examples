/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.acme.langchain4j.content.retriever;

import java.util.List;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.invocation.InvocationContext;
import dev.langchain4j.invocation.InvocationParameters;
import dev.langchain4j.rag.AugmentationRequest;
import dev.langchain4j.rag.AugmentationResult;
import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.query.Metadata;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import static org.acme.langchain4j.content.retriever.OrderRoutes.CUSTOMER_ID;

/**
 * The customer is read from the {@code X-Customer-Id} header to keep the example small. In a real application it
 * comes from the authenticated identity ({@code SecurityIdentity}), never from the question.
 */
@Path("/chat")
public class ChatResource {

    @Inject
    SupportAssistant assistant;

    @Inject
    RetrievalAugmentor augmentor;

    /** Asks the assistant; the answer is grounded in the customer's orders and the policy documents. */
    @GET
    @Produces(MediaType.TEXT_PLAIN)
    public String chat(@HeaderParam("X-Customer-Id") String customerId, @QueryParam("q") String question) {
        return assistant.answer(question, parameters(customerId));
    }

    /** The prompt the assistant would send: the question plus the retrieved content. No LLM is called. */
    @GET
    @Path("/preview")
    @Produces(MediaType.TEXT_PLAIN)
    public String preview(@HeaderParam("X-Customer-Id") String customerId, @QueryParam("q") String question) {
        UserMessage message = UserMessage.from(question);
        Metadata metadata = Metadata.builder()
                .chatMessage(message)
                .chatMemory(List.of())
                .invocationContext(InvocationContext.builder()
                        .chatMemoryId("preview")
                        .invocationParameters(parameters(customerId))
                        .build())
                .build();
        AugmentationResult result = augmentor.augment(new AugmentationRequest(message, metadata));
        return ((UserMessage) result.chatMessage()).singleText();
    }

    private static InvocationParameters parameters(String customerId) {
        if (customerId == null || customerId.isBlank()) {
            throw new BadRequestException("The X-Customer-Id header is required");
        }
        return InvocationParameters.from(CUSTOMER_ID, customerId);
    }
}
