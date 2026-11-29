package com.spacehub.controller;

import com.spacehub.form.ContactoForm;
import com.spacehub.service.ContactoService;
import jakarta.validation.Valid;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ContactoController {

    private final ContactoService mensajes;

    public ContactoController(ContactoService mensajes) {
        this.mensajes = mensajes;
    }

    @InitBinder("contactoForm")
    public void binder(WebDataBinder binder) {
        binder.setAllowedFields("nombre", "correo", "motivo", "mensaje");
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(false));
    }

    @GetMapping("/contacto")
    public String contacto(Model model) {
        model.addAttribute("contactoForm", new ContactoForm());
        return "contacto";
    }

    @PostMapping("/contacto")
    public String procesarContacto(
        @Valid @ModelAttribute ContactoForm contactoForm,
        BindingResult errores,
        RedirectAttributes flash
    ) {
        if (errores.hasErrors()) {
            return "contacto";
        }
        mensajes.guardar(contactoForm);
        flash.addFlashAttribute(
            "mensaje",
            "Mensaje recibido. El administrador revisará tu consulta."
        );
        return "redirect:/contacto";
    }
}
