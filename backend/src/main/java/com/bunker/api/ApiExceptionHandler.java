package com.bunker.api;

import com.bunker.game.GameException;
import com.bunker.room.RoomNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns rule violations from the REST endpoints into JSON errors the frontend can show. */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(GameException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView gameError(GameException e) {
        return new ErrorView(e.getMessage());
    }

    @ExceptionHandler(RoomNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorView notFound(RoomNotFoundException e) {
        return new ErrorView(e.getMessage());
    }
}
