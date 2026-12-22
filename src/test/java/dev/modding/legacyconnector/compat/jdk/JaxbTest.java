package dev.modding.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlAttribute;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import org.junit.jupiter.api.Test;

/** The bundled JAXB works on this JDK the way GT New Horizons' core mod uses it: annotated private fields, written and read back. */
public class JaxbTest {
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlRootElement(name = "CustomFuels")
    public static class Fuels {
        @XmlElement(name = "FuelItem")
        private List<Fuel> items = new ArrayList<>();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Fuel {
        @XmlAttribute(name = "BurnTime")
        private int burnTime;
    }

    @Test
    void writesAndReadsPrivateFields() throws Exception {
        Fuels fuels = new Fuels();
        Fuel coal = new Fuel();
        coal.burnTime = 1600;
        fuels.items.add(coal);

        JAXBContext context = JAXBContext.newInstance(Fuels.class);
        StringWriter xml = new StringWriter();
        context.createMarshaller().marshal(fuels, xml);
        Fuels read = (Fuels) context.createUnmarshaller().unmarshal(new StringReader(xml.toString()));

        assertEquals(1600, read.items.get(0).burnTime);
    }
}
