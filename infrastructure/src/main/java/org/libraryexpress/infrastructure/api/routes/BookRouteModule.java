package org.libraryexpress.infrastructure.api.routes;

import static org.libraryexpress.infrastructure.api.enums.HttpVerb.*;

import org.libraryexpress.domain.user.enums.Permission;
import org.libraryexpress.infrastructure.api.controller.BookController;
import org.libraryexpress.infrastructure.api.guard.AuthenticationGuard;
import org.libraryexpress.infrastructure.api.guard.PermissionGuard;
import org.libraryexpress.infrastructure.api.routing.Router;

public final class BookRouteModule implements HttpRouteModule {

    private final BookController controller;
    private final AuthenticationGuard authenticationGuard;

    public BookRouteModule(BookController controller, AuthenticationGuard authenticationGuard) {
        this.controller = controller;
        this.authenticationGuard = authenticationGuard;
    }

    @Override
    public void register(Router router) {
        router.register(
                POST, "/books", controller::register, authenticationGuard, new PermissionGuard(Permission.BOOK_WRITE));
        router.register(
                GET, "/books/{isbn}", controller::get, authenticationGuard, new PermissionGuard(Permission.BOOK_READ));
        router.register(
                GET, "/books", controller::search, authenticationGuard, new PermissionGuard(Permission.BOOK_READ));
    }
}
