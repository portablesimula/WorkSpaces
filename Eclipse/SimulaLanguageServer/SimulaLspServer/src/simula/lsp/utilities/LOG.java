package simula.lsp.utilities;

import java.io.PrintStream;

import org.eclipse.lsp4j.LogTraceParams;
import org.eclipse.lsp4j.MessageParams;
import org.eclipse.lsp4j.MessageType;
//import org.eclipse.lsp4j.TraceValue;

import simula.lsp.SimulaLanguageServer;

public class LOG {
	private enum TraceLevel { Undefined, Off, Messages, Verbose }
	private static TraceLevel traceLevel = TraceLevel.Undefined;
	
//	public static void setTraceLevel(String level) {
//		switch(level) {
//			case TraceValue.Off:      traceLevel = TraceLevel.Off; break;
//			case TraceValue.Messages: traceLevel = TraceLevel.Messages; break;
//			case TraceValue.Verbose:  traceLevel = TraceLevel.Verbose; break;
//		}
//		Util.println("LOG.setTraceLevel: " + level + " ==> traceLevel = " + traceLevel);
//	}

	public static void trace(String message) {
		// Eclipse IDE: Trace info is not implemented.
		// VsCode IDE:  Trace info is given in config file
		if(traceLevel == TraceLevel.Undefined) 
			 info(message);
		else {
			if(SimulaLanguageServer.languageClient != null && traceLevel != TraceLevel.Off) {
			    LogTraceParams params = new LogTraceParams(message);
//			    if (traceLevel == TraceLevel.Verbose && verboseDetails != null)
//			        params.setVerbose(verboseDetails);
			    SimulaLanguageServer.languageClient.logTrace(params);
			}
		}
	}
	
	public static void error(String message) {
		if(LspGlobal.INLINE_CONNECTED) {
			System.err.println(message);
//			Thread.dumpStack();
		} else if(LspGlobal.debugConsole != null) {
			LspGlobal.debugConsole.writeError(message+"\n");
//	        new Exception("LOG: Stack trace: ").printStackTrace(LspGlobal.debugConsole.getOutputStream());
		} else if(SimulaLanguageServer.languageClient != null) {
			MessageParams params = new MessageParams(MessageType.Error, message);
			SimulaLanguageServer.languageClient.logMessage(params);
		}
	}

	public static void severe(String message) {
		if(LspGlobal.INLINE_CONNECTED) {
			System.err.println(message);
			Thread.dumpStack();
		} else if(LspGlobal.debugConsole != null) {
			LspGlobal.debugConsole.writeError(message+"\n");
			PrintStream prt = LspGlobal.debugConsole.getErrorStream();
			new Exception("LOG: Stack trace: ").printStackTrace(prt);
		} else if(SimulaLanguageServer.languageClient != null) {
			MessageParams params = new MessageParams(MessageType.Error, message);
			SimulaLanguageServer.languageClient.logMessage(params);
		}
	}

	public static void warning(String message) {
//		logger.warning(message);
//		SimulaLanguageServer.languageClient.logWarning(message);
		if(LspGlobal.INLINE_CONNECTED)
			IO.println(message);
		else if(LspGlobal.debugConsole != null)
			LspGlobal.debugConsole.writeWarning(message+"\n");
		else if(SimulaLanguageServer.languageClient != null) {
			MessageParams params = new MessageParams(MessageType.Warning, message);
			SimulaLanguageServer.languageClient.logMessage(params);
		}
	}

	public static void info(String message) {
//		if(Option.verbose) {
//			logger.info(message);
//			SimulaLanguageServer.languageClient.logInfo(message);
		if(LspGlobal.INLINE_CONNECTED)
			IO.println(message);
		else if(LspGlobal.debugConsole != null)
			LspGlobal.debugConsole.write(message+"\n");
		else if(SimulaLanguageServer.languageClient != null) {
			MessageParams params = new MessageParams(MessageType.Info, message);
			SimulaLanguageServer.languageClient.logMessage(params);
		}
	}
}
