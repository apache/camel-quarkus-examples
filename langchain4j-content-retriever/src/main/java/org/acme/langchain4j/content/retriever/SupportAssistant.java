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

import dev.langchain4j.invocation.InvocationParameters;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;

/**
 * The assistant. There is no RAG code here: the support augmentor configured in application.properties retrieves
 * from the policy documents and from the orders route on every question. The invocation parameters carry the
 * customer to the route.
 */
@RegisterAiService
public interface SupportAssistant {

    @SystemMessage("""
            You are the customer support assistant of an online shop.
            Answer using ONLY the orders and the policy excerpts provided together with the question.
            Name the order number you are talking about.
            If they do not contain the answer, reply: I don't have complete information on that.
            Be concise.""")
    String answer(@UserMessage String question, InvocationParameters parameters);
}
