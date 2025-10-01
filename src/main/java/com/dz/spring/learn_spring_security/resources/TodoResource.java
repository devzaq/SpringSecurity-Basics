package com.dz.spring.learn_spring_security.resources;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

record Todo(String username, String description, LocalDate targetDate) {
}

@RestController
public class TodoResource {

    private static final List<Todo> todos;
    private Logger logger = LoggerFactory.getLogger(getClass());

    static {
        todos = new ArrayList<>();
        todos.add(new Todo("Jack", "Learn Java", LocalDate.now().plusDays(5)));
        todos.add(new Todo("Mark", "Learn DevOps", LocalDate.now().plusDays(6)));
        todos.add(new Todo("Candy", "Learn SpringSecurity", LocalDate.now().plusDays(3)));
    }

    @GetMapping("/todos")
    public List<Todo> retrieveAllTodos() {
        return todos;
    }

    @PostMapping("/users/{username}/todos")
    public void addTodo(@PathVariable("username") String username, @RequestBody Todo todo) {
//         todo.username() = username;
        Todo todoUp = new Todo(username, todo.description(), todo.targetDate());
        logger.info("Create todo: {} for user: {} ", todo, username);
        todos.add(todoUp);
        
    }

    @GetMapping("/users/{username}/todos")
    public List<Todo> getTodoByUsername(@PathVariable("username") String username) {
        return todos.stream().filter(t -> t.username().equalsIgnoreCase(username)).toList();
    }

}
