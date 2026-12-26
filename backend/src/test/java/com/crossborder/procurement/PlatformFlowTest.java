package com.crossborder.procurement;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Runs the shared platform flow suite against the unchanged H2 profile
 * (in-memory H2 in MySQL mode + local file attachment storage).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlatformFlowTest extends AbstractPlatformFlowTest {
}
