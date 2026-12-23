package com.simula.client;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.runtime.FileLocator;
import org.eclipse.lsp4e.server.ProcessStreamConnectionProvider;
import org.eclipse.lsp4j.jsonrpc.messages.Message;
import org.eclipse.lsp4j.services.LanguageServer;
import org.eclipse.lsp4j.services.TextDocumentService;
import org.eclipse.lsp4j.services.WorkspaceService;
import org.osgi.framework.FrameworkUtil;

import com.simula.client.preferences.SimulaPreferencePage2;
import com.simula.client.preferences.SimulaPreferencePage;


/// Project Structure
///
///   SimulaLspPlugin/
///   ├── META-INF/
///   │   └── MANIFEST.MF          <-- Må oppdateres
///   ├── src/                     <-- Din Java-kode for LSP-klienten
///   ├── server/                  <-- Lag mappen her hvis den ikke finnes
///   │   └── SimulaLspServer.jar  <-- LEGG FILEN HER
///   ├── build.properties         <-- Må oppdateres
///   ├── plugin.xml
///   └── .project

public class SimulaStreamConnectionProvider extends ProcessStreamConnectionProvider {

    private static volatile LanguageServer activeServer;

    /// StreamConnectionProvider provides a default handleMessage hook that
    /// LSP4E invokes on every JSON-RPC message passing between the client and server.
    /// It passes the active LanguageServer proxy directly to your provider.
    /// 
    /// It is called when a Simula source file is opened.
    @Override public void handleMessage(Message message, LanguageServer languageServer, URI rootURI) {
//        IO.println("SimulaStreamConnectionProvider.handleMessage: message="+message);
//        IO.println("SimulaStreamConnectionProvider.handleMessage: languageServer="+languageServer);
//        IO.println("SimulaStreamConnectionProvider.handleMessage: rootURI="+rootURI);
        if (languageServer != null && activeServer != languageServer) {
            activeServer = languageServer;
//            IO.println("SimulaStreamConnectionProvider.handleMessage: activeServer="+activeServer);
        }
        super.handleMessage(message, languageServer, rootURI);
    }

    public static LanguageServer getLanguageServer() {
        return activeServer;
    }

    public static TextDocumentService getTextDocumentService() {
    	if(activeServer == null) return null;
        return activeServer.getTextDocumentService();
    }

    public static WorkspaceService getWorkspaceService() {
    	if(activeServer == null) return null;
        return activeServer.getWorkspaceService();
    }

    @Override public void stop() {
        activeServer = null;
        super.stop();
    }
    
    public SimulaStreamConnectionProvider() {
        List<String> commands = new ArrayList<>();
        
        // Use the system java executable
        commands.add("java");
        commands.add("-jar");
        
        try {
            // Locate the jar inside your bundle directory structure
            URL bundleUrl = FrameworkUtil.getBundle(this.getClass()).getEntry("server/SimulaLspServer.jar");
            URL fileUrl = FileLocator.toFileURL(bundleUrl);
            File jarFile = new File(fileUrl.getPath());
            commands.add(jarFile.getAbsolutePath());            
            SimulaPreferencePage.addCommands(commands);
            SimulaPreferencePage2.addCommands(commands);
            
        } catch (IOException e) {
            // Fallback command setup or proper error logging
            e.printStackTrace();
        }

        setCommands(commands);
        setWorkingDirectory(System.getProperty("user.dir"));
    }
}
