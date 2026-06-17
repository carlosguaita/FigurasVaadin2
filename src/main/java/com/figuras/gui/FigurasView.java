package com.figuras.gui;

import com.figuras.Exceptions.ValidarTrianguloException;
import com.figuras.Interfaces.Figura2D;
import com.figuras.Interfaces.Figura3D;
import com.figuras.Modelos.Cilindro;
import com.figuras.Modelos.Circulo;
import com.figuras.Modelos.Cubo;
import com.figuras.Modelos.Figura;
import com.figuras.Modelos.Rectangulo;
import com.figuras.Modelos.Triangulo;
import com.figuras.persistencia.FiguraDocumento;
import com.figuras.persistencia.FiguraRepository;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Route("")
@PageTitle("Sistema de Figuras")
public class FigurasView extends VerticalLayout {

    private static final Logger LOGGER = LoggerFactory.getLogger(FigurasView.class);

    private final List<Figura> figuras = new ArrayList<>();
    private final FiguraRepository figuraRepository;

    private final ComboBox<String> tipoFigura = new ComboBox<>("Tipo de figura");

    private final NumberField radio = new NumberField("Radio");
    private final NumberField base = new NumberField("Base");
    private final NumberField altura = new NumberField("Altura");
    private final NumberField ladoA = new NumberField("Lado A");
    private final NumberField ladoB = new NumberField("Lado B");
    private final NumberField ladoC = new NumberField("Lado C");
    private final NumberField profundidad = new NumberField("Profundidad");

    private final Grid<FiguraResultado> grid = new Grid<>(FiguraResultado.class, false);

    public FigurasView(FiguraRepository figuraRepository) {
        this.figuraRepository = figuraRepository;

        setSizeFull();
        setSpacing(true);

        tipoFigura.setItems("Circulo", "Rectangulo", "Triangulo", "Cilindro", "Cubo");
        tipoFigura.addValueChangeListener(event -> actualizarCamposVisibles());

        configurarCamposNumericos();

        Button crearFigura = new Button("Crear figura", event -> agregarFigura());
        Button limpiar = new Button("Limpiar", event -> limpiarFormulario());

        HorizontalLayout acciones = new HorizontalLayout(crearFigura, limpiar);
        acciones.setWidthFull();

        configurarGrid();

        VerticalLayout panelFormulario = new VerticalLayout(
                new H3("Crear figura"),
                tipoFigura,
                radio,
                base,
                altura,
                ladoA,
                ladoB,
                ladoC,
                profundidad,
                acciones
        );
        panelFormulario.setWidth("360px");
        panelFormulario.setPadding(false);
        panelFormulario.setSpacing(true);

        VerticalLayout panelListado = new VerticalLayout(
                new H3("Listado de figuras"),
                grid
        );
        panelListado.setSizeFull();
        panelListado.setPadding(false);
        panelListado.setSpacing(true);
        panelListado.setFlexGrow(1, grid);

        HorizontalLayout contenidoPrincipal = new HorizontalLayout(panelFormulario, panelListado);
        contenidoPrincipal.setSizeFull();
        contenidoPrincipal.setFlexGrow(1, panelListado);

        add(
                new H2("Sistema de figuras"),
                contenidoPrincipal
        );

        setFlexGrow(1, contenidoPrincipal);

        actualizarCamposVisibles();
        cargarFigurasPersistidas();
    }

    private void configurarCamposNumericos() {
        for (NumberField campo : List.of(radio, base, altura, ladoA, ladoB, ladoC, profundidad)) {
            campo.setMin(0);
            campo.setStep(0.1);
        }
    }

    private void configurarGrid() {
        grid.addColumn(FiguraResultado::tipo).setHeader("Figura").setAutoWidth(true);
        grid.addColumn(FiguraResultado::parametros).setHeader("Parametros").setAutoWidth(true);
        grid.addColumn(FiguraResultado::area).setHeader("Area").setAutoWidth(true);
        grid.addColumn(FiguraResultado::perimetro).setHeader("Perimetro").setAutoWidth(true);
        grid.addColumn(FiguraResultado::volumen).setHeader("Volumen").setAutoWidth(true);
        grid.addColumn(FiguraResultado::areaSuperficial).setHeader("Area superficial").setAutoWidth(true);
        grid.setSizeFull();
    }

    private void actualizarCamposVisibles() {
        String tipo = tipoFigura.getValue();

        radio.setVisible(false);
        base.setVisible(false);
        altura.setVisible(false);
        ladoA.setVisible(false);
        ladoB.setVisible(false);
        ladoC.setVisible(false);
        profundidad.setVisible(false);

        if (tipo == null) {
            return;
        }

        switch (tipo) {
            case "Circulo" -> radio.setVisible(true);
            case "Rectangulo" -> {
                base.setVisible(true);
                altura.setVisible(true);
            }
            case "Triangulo" -> {
                ladoA.setVisible(true);
                ladoB.setVisible(true);
                ladoC.setVisible(true);
            }
            case "Cilindro" -> {
                radio.setVisible(true);
                altura.setVisible(true);
            }
            case "Cubo" -> {
                base.setVisible(true);
                altura.setVisible(true);
                profundidad.setVisible(true);
            }
            default -> {
            }
        }
    }

    private void agregarFigura() {
        try {
            Figura figura = crearFiguraDesdeFormulario();
            calcularPropiedades(figura);
            persistirFigura(figura);
            figuras.add(figura);
            actualizarGrid();
            Notification.show("Figura creada correctamente");
            limpiarFormulario();
        } catch (IllegalArgumentException | ValidarTrianguloException ex) {
            Notification.show(ex.getMessage(), 3000, Notification.Position.MIDDLE);
        } catch (RuntimeException ex) {
            LOGGER.error("No se pudo persistir la figura en MongoDB", ex);
            Notification.show("No se pudo guardar en MongoDB", 3000, Notification.Position.MIDDLE);
        }
    }

    private void cargarFigurasPersistidas() {
        try {
            LOGGER.info("Intentando conectar a MongoDB...");
            List<Figura> cargadas = figuraRepository.findAll().stream()
                    .map(this::mapearDocumento)
                    .filter(Objects::nonNull)
                    .toList();
            figuras.addAll(cargadas);
            actualizarGrid();
            LOGGER.info("Se cargaron {} figuras desde MongoDB", cargadas.size());
        } catch (RuntimeException ex) {
            LOGGER.error("No se pudieron cargar las figuras desde MongoDB. Continuando sin persistencia", ex);
            Notification.show("Advertencia: No se conectó a MongoDB. Los datos se perderán al cerrar.", 
                    5000, Notification.Position.TOP_CENTER);
        }
    }

    private void persistirFigura(Figura figura) {
        FiguraDocumento documento = mapearDocumento(figura);
        figuraRepository.save(documento);
    }

    private FiguraDocumento mapearDocumento(Figura figura) {
        FiguraDocumento documento = new FiguraDocumento();

        if (figura instanceof Cilindro cilindro) {
            documento.setTipo("Cilindro");
            documento.setRadio(cilindro.getRadio());
            documento.setAltura(cilindro.getAltura());
            return documento;
        }

        if (figura instanceof Cubo cubo) {
            documento.setTipo("Cubo");
            documento.setBase(cubo.getBase());
            documento.setAltura(cubo.getAltura());
            documento.setProfundidad(cubo.getProf());
            return documento;
        }

        if (figura instanceof Circulo circulo) {
            documento.setTipo("Circulo");
            documento.setRadio(circulo.getRadio());
            return documento;
        }

        if (figura instanceof Rectangulo rectangulo) {
            documento.setTipo("Rectangulo");
            documento.setBase(rectangulo.getBase());
            documento.setAltura(rectangulo.getAltura());
            return documento;
        }

        if (figura instanceof Triangulo triangulo) {
            documento.setTipo("Triangulo");
            documento.setLadoA(triangulo.getLadoA());
            documento.setLadoB(triangulo.getLadoB());
            documento.setLadoC(triangulo.getLadoC());
            return documento;
        }

        throw new IllegalArgumentException("Tipo de figura no soportado para persistencia");
    }

    private Figura mapearDocumento(FiguraDocumento documento) {
        String tipo = documento.getTipo();
        if (tipo == null || tipo.isBlank()) {
            return null;
        }

        try {
            return switch (tipo) {
                case "Circulo" -> new Circulo(requerido(documento.getRadio(), "radio"));
                case "Rectangulo" -> new Rectangulo(
                        requerido(documento.getBase(), "base"),
                        requerido(documento.getAltura(), "altura")
                );
                case "Triangulo" -> {
                    double a = requerido(documento.getLadoA(), "lado A");
                    double b = requerido(documento.getLadoB(), "lado B");
                    double c = requerido(documento.getLadoC(), "lado C");
                    validarTriangulo(a, b, c);
                    yield new Triangulo(a, b, c);
                }
                case "Cilindro" -> new Cilindro(
                        requerido(documento.getRadio(), "radio"),
                        requerido(documento.getAltura(), "altura")
                );
                case "Cubo" -> new Cubo(
                        requerido(documento.getBase(), "base"),
                        requerido(documento.getAltura(), "altura"),
                        requerido(documento.getProfundidad(), "profundidad")
                );
                default -> null;
            };
        } catch (IllegalArgumentException | ValidarTrianguloException ex) {
            LOGGER.warn("Documento invalido omitido. id={}", documento.getId(), ex);
            return null;
        }
    }

    private Figura crearFiguraDesdeFormulario() throws ValidarTrianguloException {
        String tipo = tipoFigura.getValue();
        if (tipo == null || tipo.isBlank()) {
            throw new IllegalArgumentException("Seleccione un tipo de figura");
        }

        return switch (tipo) {
            case "Circulo" -> new Circulo(requerido(radio, "radio"));
            case "Rectangulo" -> new Rectangulo(requerido(base, "base"), requerido(altura, "altura"));
            case "Triangulo" -> {
                double a = requerido(ladoA, "lado A");
                double b = requerido(ladoB, "lado B");
                double c = requerido(ladoC, "lado C");
                validarTriangulo(a, b, c);
                yield new Triangulo(a, b, c);
            }
            case "Cilindro" -> new Cilindro(requerido(radio, "radio"), requerido(altura, "altura"));
            case "Cubo" -> new Cubo(requerido(base, "base"), requerido(altura, "altura"), requerido(profundidad, "profundidad"));
            default -> throw new IllegalArgumentException("No existe la opcion seleccionada");
        };
    }

    private double requerido(NumberField campo, String nombre) {
        Double valor = campo.getValue();
        if (valor == null) {
            throw new IllegalArgumentException("Ingrese " + nombre);
        }
        return valor;
    }

    private double requerido(Double valor, String nombre) {
        if (valor == null) {
            throw new IllegalArgumentException("Falta " + nombre + " en MongoDB");
        }
        return valor;
    }

    private void actualizarGrid() {
        List<FiguraResultado> resultados = figuras.stream()
                .map(this::mapearResultado)
                .toList();
        grid.setItems(resultados);
    }

    private FiguraResultado mapearResultado(Figura figura) {
        calcularPropiedades(figura);

        if (figura instanceof Circulo circulo && !(figura instanceof Cilindro)) {
            return new FiguraResultado(
                    "Circulo",
                    "Radio=" + circulo.getRadio(),
                    figura.getArea(),
                    figura.getPer(),
                    null,
                    null
            );
        }

        if (figura instanceof Rectangulo rectangulo && !(figura instanceof Cubo)) {
            return new FiguraResultado(
                    "Rectangulo",
                    "Base=" + rectangulo.getBase() + ", Altura=" + rectangulo.getAltura(),
                    figura.getArea(),
                    figura.getPer(),
                    null,
                    null
            );
        }

        if (figura instanceof Triangulo triangulo) {
            return new FiguraResultado(
                    "Triangulo",
                    "A=" + triangulo.getLadoA() + ", B=" + triangulo.getLadoB() + ", C=" + triangulo.getLadoC(),
                    figura.getArea(),
                    figura.getPer(),
                    null,
                    null
            );
        }

        if (figura instanceof Cilindro cilindro) {
            return new FiguraResultado(
                    "Cilindro",
                    "Radio=" + cilindro.getRadio() + ", Altura=" + cilindro.getAltura(),
                    figura.getArea(),
                    figura.getPer(),
                    figura.getVolumen(),
                    figura.getAreaSuperficial()
            );
        }

        if (figura instanceof Cubo cubo) {
            return new FiguraResultado(
                    "Cubo",
                    "Base=" + cubo.getBase() + ", Altura=" + cubo.getAltura() + ", Profundidad=" + cubo.getProf(),
                    figura.getArea(),
                    figura.getPer(),
                    figura.getVolumen(),
                    figura.getAreaSuperficial()
            );
        }

        return new FiguraResultado("Figura", "-", figura.getArea(), figura.getPer(), figura.getVolumen(), figura.getAreaSuperficial());
    }

    private void calcularPropiedades(Figura figura) {
        ((Figura2D) figura).calcularPerimetro();
        ((Figura2D) figura).calcularArea();
        if (figura instanceof Figura3D figura3D) {
            figura3D.calcularVolumen();
            figura3D.calcularAreaSuperficial();
        }
    }

    private void validarTriangulo(double ladoA, double ladoB, double ladoC) throws ValidarTrianguloException {
        double ladoMayor;
        double lado1;
        double lado2;

        if (ladoA >= ladoB && ladoA >= ladoC) {
            ladoMayor = ladoA;
            lado1 = ladoB;
            lado2 = ladoC;
        } else if (ladoB >= ladoA && ladoB >= ladoC) {
            ladoMayor = ladoB;
            lado1 = ladoA;
            lado2 = ladoC;
        } else {
            ladoMayor = ladoC;
            lado1 = ladoA;
            lado2 = ladoB;
        }

        if (ladoMayor >= (lado1 + lado2)) {
            throw new ValidarTrianguloException("Error: No es un triangulo");
        }
    }

    private void limpiarFormulario() {
        radio.clear();
        base.clear();
        altura.clear();
        ladoA.clear();
        ladoB.clear();
        ladoC.clear();
        profundidad.clear();
    }

    private record FiguraResultado(
            String tipo,
            String parametros,
            Double area,
            Double perimetro,
            Double volumen,
            Double areaSuperficial
    ) {
    }
}

