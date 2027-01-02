package com.mapmeet.api.support;

import com.mapmeet.api.domain.member.application.MemberLock;
import com.mapmeet.api.domain.member.application.MemberWithdrawer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * API·서비스 통합 테스트의 부모 클래스. 전체 애플리케이션 + 실제 MySQL로 돈다.
 * <ul>
 * <li>테스트 메서드에 트랜잭션을 걸지 않는다. 데이터는 실제로 커밋되고, 테스트가 끝나면 DatabaseCleaner가 비운다.</li>
 * <li>시계는 매 테스트 전에 {@link TestClock#DEFAULT_NOW}로 돌아간다.</li>
 * <li>주기 작업(@Scheduled)은 꺼 둔다. 작업을 검사할 때는 스케줄러의 메서드를 직접 부른다.</li>
 * <li>하위 클래스에서 @MockitoBean 등을 추가하면 컨텍스트가 새로 떠서 느려지니 꼭 필요할 때만 쓴다.</li>
 * </ul>
 */
@SpringBootTest(properties = "mapmeet.scheduling.enabled=false")
@ActiveProfiles("local")
@AutoConfigureMockMvc
@Import({ TestHarnessConfiguration.class, TestPasswordEncoderConfiguration.class, TestAuth.class,
		DatabaseCleaner.class })
public abstract class IntegrationTestSupport {

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	protected TestFixtures fixtures;

	@Autowired
	protected TestAuth auth;

	@Autowired
	protected TestClock clock;

	@Autowired
	private DatabaseCleaner databaseCleaner;

	@Autowired
	private PlatformTransactionManager harnessTransactionManager;

	@Autowired
	private MemberLock memberLock;

	@Autowired
	private MemberWithdrawer memberWithdrawer;

	@BeforeEach
	void resetHarnessClock() {
		this.clock.reset();
	}

	@AfterEach
	void cleanHarnessDatabase() {
		this.databaseCleaner.clean();
	}

	/** 실제 탈퇴 코드로 지금 탈퇴시킨다. 비밀번호 확인만 건너뛴다. 트랜잭션 안에서 부르면 거기에 참여한다 */
	protected void withdrawMember(long memberId) {
		new TransactionTemplate(this.harnessTransactionManager).executeWithoutResult(
				(status) -> this.memberWithdrawer.withdraw(this.memberLock.lockActive(memberId), this.clock.now()));
	}

}
