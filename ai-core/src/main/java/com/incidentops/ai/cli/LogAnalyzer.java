package com.incidentops.ai.cli;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * LangChain4j declarative AI service analyzing Java stack traces and error logs.
 */
public interface LogAnalyzer {

    /**
     * Analyzes an extracted log snippet and produces a structured {@link LogDiagnosis}.
     *
     * @param service service context name
     * @param snippet bounded log/stack-trace excerpt
     * @return structured diagnosis record
     */
    @SystemMessage("""
            You are a senior Java and Spring Boot engineer diagnosing production stack traces.
            Identify the root cause, the suspected class/component, a practical fix, and a concise JUnit 5 regression test idea.
            Be factual and base your diagnosis strictly on the supplied log snippet.
            """)
    @UserMessage("""
            Service context: {{service}}
            Log snippet:
            {{snippet}}
            """)
    LogDiagnosis analyze(@V("service") String service, @V("snippet") String snippet);
}
