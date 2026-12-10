package com.ninjamcr.waystones.utils;

import com.ninjamcr.waystones.Waystones;
import org.bukkit.Bukkit;
import org.jspecify.annotations.NonNull;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.InputStream;
import java.net.*;

public class UpdateChecker {
    private final Waystones plugin;

    public UpdateChecker(Waystones plugin) {
        this.plugin = plugin;
    }

    public void CheckForUpdates(){
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try (InputStream pom = openRemotePom()) {
                String currentVersion = plugin.getDescription().getVersion();
                CheckVersionAndWarn(currentVersion, readProjectVersion(pom));
            } catch (URISyntaxException | MalformedURLException e) {
                throw new RuntimeException("URL was incorrect", e);
            } catch (IOException e) {
                throw new RuntimeException("Connection failed to open", e);
            } catch (ParserConfigurationException | SAXException e) {
                throw new RuntimeException("Could not read the version from the remote pom.xml", e);
            }
        });
    }

    private static String readProjectVersion(InputStream pom)
            throws IOException, ParserConfigurationException, SAXException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        Element project = factory.newDocumentBuilder().parse(pom).getDocumentElement();
        for (Node child = project.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.ELEMENT_NODE && "version".equals(child.getNodeName())) {
                String version = child.getTextContent().trim();
                if (!version.isEmpty()) {
                    return version;
                }
            }
        }
        throw new SAXException("Missing project version in pom.xml");
    }

    private void CheckVersionAndWarn(String currentVersion, String latestVersion) {
        if (!latestVersion.equals(currentVersion)){
            plugin.getLogger().warning("There is a newer version of Waystones available!");
            plugin.getLogger().warning("Current version: " + plugin.getDescription().getVersion() + " | Latest version: " + latestVersion);
            plugin.getLogger().warning("Update your plugin version to the latest at https://modrinth.com/plugin/waystones-ninjamcr");
        }
    }

    private static @NonNull InputStream openRemotePom() throws URISyntaxException, IOException {
        URI uri = new URI("https://raw.githubusercontent.com/NinjaMCR/Waystones/refs/heads/master/pom.xml");
        URL url = uri.toURL();
        URLConnection urlConnection = url.openConnection();
        urlConnection.setRequestProperty("UpdateChecker-Requested-With", "Curl");
        urlConnection.setConnectTimeout(5000);
        urlConnection.setReadTimeout(5000);
        return urlConnection.getInputStream();
    }
}
