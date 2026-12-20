package com.prepguard.mcp;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

import com.prepguard.config.CurrentUser;
import com.prepguard.interview.agent.IntakeAgentService;
import com.prepguard.interview.application.InterviewApplicationService;
import com.prepguard.interview.application.RequestRateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

class McpToolContractsTest {
    @Test
    void createsToolSchemasFromRecordContracts() {
        var beanFactory = new StaticListableBeanFactory();
        beanFactory.addBean("intakeAgentService", mock(IntakeAgentService.class));
        beanFactory.addBean("interviewApplicationService", mock(InterviewApplicationService.class));
        var tools = new PrepGuardMcpTools(
            beanFactory.getBeanProvider(IntakeAgentService.class),
            beanFactory.getBeanProvider(InterviewApplicationService.class),
            mock(CurrentUser.class),
            mock(RequestRateLimiter.class)
        );

        var provider = MethodToolCallbackProvider.builder()
            .toolObjects(tools)
            .build();

        assertNotNull(provider.getToolCallbacks());
    }
}
