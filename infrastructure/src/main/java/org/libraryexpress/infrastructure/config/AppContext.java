package org.libraryexpress.infrastructure.config;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import javax.sql.DataSource;
import org.libraryexpress.application.auth.usecase.ActivateAccount;
import org.libraryexpress.application.auth.usecase.Login;
import org.libraryexpress.application.auth.usecase.Logout;
import org.libraryexpress.application.auth.usecase.Refresh;
import org.libraryexpress.application.book.mapper.BookMapper;
import org.libraryexpress.application.book.usecase.FindBook;
import org.libraryexpress.application.book.usecase.RegisterBook;
import org.libraryexpress.application.book.usecase.SearchBooks;
import org.libraryexpress.application.customer.mapper.CustomerMapper;
import org.libraryexpress.application.customer.usecase.CreateCustomer;
import org.libraryexpress.application.customer.usecase.FindCustomer;
import org.libraryexpress.application.customer.usecase.SearchCustomers;
import org.libraryexpress.application.customer.usecase.UpdateCustomerEmail;
import org.libraryexpress.application.loan.mapper.LoanMapper;
import org.libraryexpress.application.loan.usecase.CloseOverdueLoan;
import org.libraryexpress.application.loan.usecase.CreateLoan;
import org.libraryexpress.application.loan.usecase.LoanReturn;
import org.libraryexpress.application.loan.usecase.SearchLoans;
import org.libraryexpress.application.user.usecase.CreateSuperAdmin;
import org.libraryexpress.application.user.usecase.CreateUser;
import org.libraryexpress.application.user.usecase.ReissueActivationToken;
import org.libraryexpress.application.user.usecase.UnlockUser;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.auth.security.TokenVerifier;
import org.libraryexpress.domain.book.gateway.BookMetadataGateway;
import org.libraryexpress.domain.book.validator.BookAvailabilityValidator;
import org.libraryexpress.domain.core.repository.TransactionManager;
import org.libraryexpress.domain.identity.entity.Identity;
import org.libraryexpress.domain.identity.security.PasswordHasher;
import org.libraryexpress.domain.identity.valueobject.PasswordHash;
import org.libraryexpress.domain.loan.validator.LoanEligibilityValidator;
import org.libraryexpress.domain.loan.validator.LoanPeriodValidator;
import org.libraryexpress.infrastructure.api.controller.*;
import org.libraryexpress.infrastructure.api.guard.AuthenticationGuard;
import org.libraryexpress.infrastructure.api.guard.CreateSuperAdminGuard;
import org.libraryexpress.infrastructure.api.routes.*;
import org.libraryexpress.infrastructure.api.routing.openApi.OpenApiContractHandler;
import org.libraryexpress.infrastructure.api.routing.openApi.SwaggerUiHandler;
import org.libraryexpress.infrastructure.config.database.ConnectionProvider;
import org.libraryexpress.infrastructure.config.database.transaction.TransactionAwareDataSource;
import org.libraryexpress.infrastructure.gateway.BookMetadataGatewayFactory;
import org.libraryexpress.infrastructure.gateway.adapter.NativeHttpClient;
import org.libraryexpress.infrastructure.gateway.aws.AwsSecretsManager;
import org.libraryexpress.infrastructure.gateway.aws.ConfigSecretProvider;
import org.libraryexpress.infrastructure.gateway.aws.SecretProvider;
import org.libraryexpress.infrastructure.repository.jdbc.*;
import org.libraryexpress.infrastructure.security.Argon2Settings;
import org.libraryexpress.infrastructure.security.Argon2idPasswordHasher;
import org.libraryexpress.infrastructure.security.BoundedPasswordHasher;
import org.libraryexpress.infrastructure.security.jwt.*;

public class AppContext {

    private static final Clock clock = Clock.systemUTC();

    private final Routes routes;

    public AppContext(ConnectionProvider connectionProvider) {
        DataSource dataSource = connectionProvider.getDataSource();

        Database database = new Database(dataSource);
        Repositories repositories = new Repositories(database.transactionAwareDataSource);
        Validators validators = new Validators(repositories);
        Security security = new Security();
        Gateways gateways = new Gateways();
        UseCases useCases = new UseCases(database.transactionManager, repositories, validators, gateways, security);
        Controllers controllers = new Controllers(useCases, security);
        Documentation documentation = new Documentation();
        Guards guards = new Guards(controllers, repositories, security);
        this.routes = new Routes(guards, controllers, documentation);
    }

    public RouteOrchestrator orchestrator() {
        return routes.orchestrator;
    }

    private static final class Routes {

        private final RouteOrchestrator orchestrator;

        private Routes(Guards guards, Controllers controllers, Documentation documentation) {
            BookRouteModule bookRouteModule =
                    new BookRouteModule(controllers.bookController, guards.authenticationGuard);
            CustomerRouteModule customerRouteModule =
                    new CustomerRouteModule(controllers.customerController, guards.authenticationGuard);
            LoanRouteModule loanRouteModule =
                    new LoanRouteModule(controllers.loanController, guards.authenticationGuard);
            DocsRouteModule docsRouteModule =
                    new DocsRouteModule(documentation.openApiContractHandler, documentation.swaggerUiHandler);
            RestrictRouteModule restrictRouteModule =
                    new RestrictRouteModule(controllers.restrictController, guards.createSuperAdminGuard);
            AuthRouteModule authRouteModule = new AuthRouteModule(
                    controllers.authController, controllers.jwksController, guards.authenticationGuard);
            UserRouteModule userRouteModule =
                    new UserRouteModule(controllers.userController, guards.authenticationGuard);
            this.orchestrator = new RouteOrchestrator(
                    bookRouteModule,
                    customerRouteModule,
                    loanRouteModule,
                    docsRouteModule,
                    restrictRouteModule,
                    authRouteModule,
                    userRouteModule);
        }
    }

    private static final class Database {

        private final TransactionManager transactionManager;
        private final DataSource transactionAwareDataSource;

        private Database(DataSource dataSource) {
            this.transactionManager = new TransactionManagerDb(dataSource);
            this.transactionAwareDataSource = new TransactionAwareDataSource(dataSource);
        }
    }

    private static final class Repositories {

        private final BookDbRepository bookRepository;
        private final CustomerDbRepository customerRepository;
        private final LoanDbRepository loanRepository;
        private final UserDbRepository userDbRepository;
        private final SessionDbRepository sessionDbRepository;

        private Repositories(DataSource dataSource) {
            this.bookRepository = new BookDbRepository(dataSource);
            this.customerRepository = new CustomerDbRepository(dataSource);
            this.loanRepository = new LoanDbRepository(dataSource);
            this.userDbRepository = new UserDbRepository(dataSource);
            this.sessionDbRepository = new SessionDbRepository(dataSource);
        }
    }

    private static final class Validators {

        private final BookAvailabilityValidator bookAvailabilityValidator;
        private final LoanEligibilityValidator loanEligibilityValidator;
        private final LoanPeriodValidator loanPeriodValidator;

        private Validators(Repositories repositories) {
            this.bookAvailabilityValidator = new BookAvailabilityValidator(repositories.bookRepository);
            this.loanEligibilityValidator = new LoanEligibilityValidator(repositories.loanRepository);
            this.loanPeriodValidator = new LoanPeriodValidator();
        }
    }

    private static final class Gateways {

        private final NativeHttpClient nativeHttpClient;
        private final BookMetadataGateway bookMetadataGateway;

        private Gateways() {
            this.nativeHttpClient = new NativeHttpClient();
            this.bookMetadataGateway = BookMetadataGatewayFactory.create(ConfigRegistry.getAppEnv(), nativeHttpClient);
        }
    }

    private static final class UseCases {

        private final CreateCustomer createCustomer;
        private final FindCustomer findCustomer;
        private final SearchCustomers searchCustomers;
        private final UpdateCustomerEmail updateCustomerEmail;
        private final RegisterBook registerBook;
        private final FindBook findBook;
        private final SearchBooks searchBooks;
        private final CreateLoan createLoan;
        private final SearchLoans searchLoans;
        private final LoanReturn loanReturn;
        private final CloseOverdueLoan closeOverdueLoan;
        private final CreateSuperAdmin createSuperAdmin;
        private final Login login;
        private final ActivateAccount activateAccount;
        private final CreateUser createUser;
        private final ReissueActivationToken reissueActivationToken;
        private final Refresh refresh;
        private final Logout logout;
        private final UnlockUser unlockUser;

        private UseCases(
                TransactionManager transactionManager,
                Repositories repositories,
                Validators validators,
                Gateways gateways,
                Security security) {
            this.createCustomer = new CreateCustomer(repositories.customerRepository, CustomerMapper.INSTANCE);
            this.findCustomer = new FindCustomer(repositories.customerRepository, CustomerMapper.INSTANCE);
            this.searchCustomers = new SearchCustomers(repositories.customerRepository, CustomerMapper.INSTANCE);
            this.updateCustomerEmail =
                    new UpdateCustomerEmail(repositories.customerRepository, CustomerMapper.INSTANCE);

            this.registerBook =
                    new RegisterBook(repositories.bookRepository, gateways.bookMetadataGateway, BookMapper.INSTANCE);
            this.findBook = new FindBook(repositories.bookRepository, BookMapper.INSTANCE);
            this.searchBooks = new SearchBooks(repositories.bookRepository, BookMapper.INSTANCE);

            this.createLoan = new CreateLoan(
                    transactionManager,
                    repositories.loanRepository,
                    repositories.bookRepository,
                    repositories.customerRepository,
                    validators.loanEligibilityValidator,
                    validators.bookAvailabilityValidator,
                    validators.loanPeriodValidator);
            this.searchLoans = new SearchLoans(repositories.loanRepository, LoanMapper.INSTANCE);
            this.loanReturn =
                    new LoanReturn(transactionManager, repositories.loanRepository, repositories.bookRepository, clock);
            this.closeOverdueLoan = new CloseOverdueLoan(repositories.loanRepository, clock);

            this.createSuperAdmin =
                    new CreateSuperAdmin(repositories.userDbRepository, security.passwordHasher, transactionManager);

            this.login = new Login(
                    repositories.userDbRepository,
                    repositories.sessionDbRepository,
                    security.passwordHasher,
                    security.dummyPasswordHash,
                    security.tokenIssuer,
                    transactionManager,
                    clock);
            this.activateAccount = new ActivateAccount(
                    security.tokenVerifier,
                    repositories.sessionDbRepository,
                    repositories.userDbRepository,
                    security.passwordHasher,
                    transactionManager,
                    clock);
            this.createUser = new CreateUser(
                    repositories.userDbRepository,
                    repositories.sessionDbRepository,
                    security.tokenIssuer,
                    transactionManager,
                    clock,
                    Duration.ofMinutes(ConfigRegistry.getJwtActivationTtlMinutes()));
            this.reissueActivationToken = new ReissueActivationToken(
                    repositories.userDbRepository,
                    repositories.sessionDbRepository,
                    security.tokenIssuer,
                    transactionManager,
                    clock,
                    Duration.ofMinutes(ConfigRegistry.getJwtActivationTtlMinutes()));
            this.refresh = new Refresh(
                    security.tokenVerifier,
                    security.tokenIssuer,
                    repositories.sessionDbRepository,
                    repositories.userDbRepository,
                    clock);
            this.logout = new Logout(repositories.sessionDbRepository, clock);
            this.unlockUser = new UnlockUser(repositories.userDbRepository);
        }
    }

    private static final class Controllers {

        private final BookController bookController;
        private final CustomerController customerController;
        private final LoanController loanController;
        private final RestrictController restrictController;
        private final JwksController jwksController;
        private final AuthController authController;
        private final UserController userController;

        private Controllers(UseCases useCases, Security security) {
            this.bookController = new BookController(useCases.registerBook, useCases.findBook, useCases.searchBooks);
            this.customerController = new CustomerController(
                    useCases.createCustomer, useCases.updateCustomerEmail, useCases.searchCustomers);
            this.loanController = new LoanController(
                    useCases.createLoan, useCases.searchLoans, useCases.loanReturn, useCases.closeOverdueLoan);
            this.restrictController = new RestrictController(useCases.createSuperAdmin);
            this.jwksController = new JwksController(security.jwtKeySet);
            this.authController =
                    new AuthController(useCases.login, useCases.activateAccount, useCases.refresh, useCases.logout);
            this.userController =
                    new UserController(useCases.createUser, useCases.reissueActivationToken, useCases.unlockUser);
        }
    }

    private static final class Security {

        private final PasswordHasher passwordHasher;
        private final SecretProvider secretProvider;
        private final String secretId;
        private final JwtKeySet jwtKeySet;
        private final TokenIssuer tokenIssuer;
        private final TokenVerifier tokenVerifier;
        private final PasswordHash dummyPasswordHash;

        private Security() {
            Argon2Settings argon2Settings = new Argon2Settings(
                    ConfigRegistry.getArgon2MemoryKib(),
                    ConfigRegistry.getArgon2Iterations(),
                    ConfigRegistry.getArgon2Parallelism());
            var argon2idPasswordHasher = new Argon2idPasswordHasher(argon2Settings);
            this.passwordHasher = new BoundedPasswordHasher(
                    argon2idPasswordHasher,
                    ConfigRegistry.getAuthHashMaxConcurrency(),
                    Duration.ofMillis(ConfigRegistry.getAuthHashQueueTimeoutMs()));

            this.dummyPasswordHash = Identity.createPasswordHash(
                    passwordHasher, UUID.randomUUID().toString());

            this.secretProvider = (ConfigRegistry.getAppEnv().equals("prod"))
                    ? new AwsSecretsManager()
                    : new ConfigSecretProvider(String::strip);
            this.secretId = ConfigRegistry.getAwsSecretId();

            JwtSettings jwtSettings = new JwtSettings(
                    ConfigRegistry.getJwtIssuer(),
                    ConfigRegistry.getJwtAccessAudience(),
                    ConfigRegistry.getJwtRefreshAudience(),
                    ConfigRegistry.getJwtActivationAudience(),
                    Duration.ofMinutes(ConfigRegistry.getJwtAccessTtlMinutes()),
                    Duration.ofMinutes(ConfigRegistry.getJwtRefreshTtlMinutes()),
                    Duration.ofMinutes(ConfigRegistry.getJwtActivationTtlMinutes()));
            this.jwtKeySet =
                    JwtKeySetLoader.load(ConfigRegistry.getJwtSecret().orElse(null), ConfigRegistry.getAppEnv());
            this.tokenIssuer = new NimbusTokenIssuer(jwtKeySet, jwtSettings, clock);
            this.tokenVerifier = new NimbusTokenVerifier(jwtKeySet, jwtSettings, clock);
        }
    }

    private static final class Guards {

        private CreateSuperAdminGuard createSuperAdminGuard;
        private final AuthenticationGuard authenticationGuard;

        private Guards(Controllers controllers, Repositories repositories, Security security) {
            this.createSuperAdminGuard = new CreateSuperAdminGuard(
                    repositories.userDbRepository, security.secretProvider, security.secretId);
            this.authenticationGuard =
                    new AuthenticationGuard(security.tokenVerifier, repositories.userDbRepository, clock);
        }
    }

    private static final class Documentation {

        private final OpenApiContractHandler openApiContractHandler;
        private final SwaggerUiHandler swaggerUiHandler;

        private Documentation() {
            this.openApiContractHandler = new OpenApiContractHandler();
            this.swaggerUiHandler = new SwaggerUiHandler();
        }
    }
}
