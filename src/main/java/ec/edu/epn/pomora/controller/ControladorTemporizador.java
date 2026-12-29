package ec.edu.epn.pomora.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ControladorTemporizador {

    @GetMapping("/")
    public String mostrarTemporizador() {
        return "temporizador";
    }
}
