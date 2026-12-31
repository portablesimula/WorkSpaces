package simula.lsp.builder.token;

import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import simula.lsp.LspDocument;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.SyntaxElement;
import simula.lsp.syntaxClass.Type;
import simula.lsp.syntaxClass.declaration.StandardClass;
import simula.lsp.syntaxClass.expression.Expression;
import simula.lsp.syntaxClass.statement.DummyStatement;
import simula.lsp.syntaxClass.statement.InlineStatement;
import simula.lsp.syntaxClass.statement.StandaloneExpression;
import simula.lsp.utilities.Util;

public class LexTokenRange {
	public Object owner;
	
	private LexToken firstParserToken;
	private LexToken lastParserToken;

	public LexTokenRange(Object owner) {
		this.owner = owner;
//		Util.println("NEW LexTokenRange: " + this);
	}

//	public LexTokenRange(LexToken firstParserToken) {
//		this.firstParserToken = firstParserToken;
//		if(! Option.TESTING_LEX_RANGE)
//			this.lastParserToken = firstParserToken;
////		Util.println("NEW LexTokenRange(1): " + this);
//	}
//	
//	public LexTokenRange(LexToken firstParserToken, LexToken lastParserToken) {
//		this.firstParserToken = firstParserToken;
//		this.lastParserToken = lastParserToken;
////		Util.println("NEW LexTokenRange(2): " + this);
//	}

	public void setRange(LexTokenRange tokenRange) {
		if(this.firstParserToken != null) Util.IERR(""+firstParserToken);
		if(this.lastParserToken != null) Util.IERR(""+lastParserToken);
		this.firstParserToken = tokenRange.firstParserToken;
		this.lastParserToken = tokenRange.lastParserToken;
		if(firstParserToken == null) Util.IERR("");
		if(lastParserToken == null) Util.IERR("");
	}

	public void setRange(LexToken firstParserToken, LexToken lastParserToken) {
//		if(this.firstParserToken != null) Util.IERR(""+firstParserToken);
//		if(this.lastParserToken != null) Util.IERR(""+lastParserToken);
		this.firstParserToken = firstParserToken;
		this.lastParserToken = lastParserToken;
		if(firstParserToken == null) Util.IERR("");
		if(lastParserToken == null) Util.IERR("");
	}

	public void setRange(Identifier identifier) {
//		if(this.firstParserToken != null) Util.IERR(""+firstParserToken);
//		if(this.lastParserToken != null) Util.IERR(""+lastParserToken);
		this.firstParserToken = identifier;
		this.lastParserToken = identifier;
		if(identifier == null) Util.IERR("");
	}

	public void verify(SyntaxElement elt) {
		if(owner == null) return;
		if(elt instanceof Expression) return;
		if(elt instanceof InlineStatement) return;
		if(elt instanceof DummyStatement) return;
		if(elt instanceof StandaloneExpression) return;
		if(elt instanceof StandardClass) return;
		if(elt instanceof Type) return;
		String test = verifyTest();
		String mss = test + ": in " + elt.getClass().getSimpleName() + " " + elt + " LexTokenRange: " + this;
//		if(test != null) { Util.println(mss); Thread.dumpStack(); }
		if(test != null) Util.IERR(owner.getClass().getSimpleName() + ": " + mss);
	}
	
	private String verifyTest() {
		if(firstParserToken == null) return("LexTokenRange.verify: FAILED: firstParserToken == null");
		if(lastParserToken == null) return("LexTokenRange.verify: FAILED: lastParserToken == null");
		int firstLine = firstParserToken.lineNumber;
		int firstColumn = firstParserToken.column;
		int lastLine = lastParserToken.lineNumber;
		int lastColumn = lastParserToken.column;
		if(firstLine < 0) return("LexTokenRange.verify: FAILED: firstLine < 0: " + firstLine);
		if(lastLine < firstLine) return("LexTokenRange.verify: FAILED: firstLine < lastLine: " + firstLine + " < " + lastLine);
		if(firstColumn < 0) return("LexTokenRange.verify: FAILED: firstColumn < 0: " + firstColumn);
		if(lastColumn < 0) return("LexTokenRange.verify: FAILED: lastColumn < 0: " + lastColumn);
		return null;
	}

	public LspDocument getDocumentManager() {
		if(firstParserToken == null) return null;
		return firstParserToken.simBuilder.lspDocument;
	}
	
	public SimulaBuilder getSimBuilder() {
		if(firstParserToken == null) return null;
		return firstParserToken.simBuilder;
	}

	public SimulaCoder getSimCoder() {
		if(firstParserToken == null) return null;
		return firstParserToken.simBuilder.lspDocument.currentSimCoder;
	}

	public void setFirstParserToken(LexToken lexToken) {
//		if(firstParserToken != null) Util.IERR(""+firstParserToken);
		firstParserToken = lexToken;
//		if(lastParserToken == null) lastParserToken = lexToken;
		if(firstParserToken == null) Util.IERR("");
	}
	public void setLastParserToken(LexToken lexToken) {
//		if(lastParserToken != null) Util.IERR(""+lastParserToken);
		lastParserToken = lexToken;
//		if(firstParserToken == null) firstParserToken = lexToken;
		if(lastParserToken == null) Util.IERR("");
	}
	public LexToken getFirstParserToken() {
		return firstParserToken;
	}
	public LexToken getLastParserToken() {
		return lastParserToken;
	}
	
	public Range getLexRange() {
		Position firstLexPosition;
		Position lastLexPosition;
		if(firstParserToken != null) {
			firstLexPosition = new Position(firstParserToken.lineNumber, firstParserToken.column);
			if(lastParserToken != null) {
				lastLexPosition = new Position(lastParserToken.lineNumber, lastParserToken.column + lastParserToken.length);
			} else {
				lastLexPosition = firstLexPosition;
			}
		} else {
			firstLexPosition = new Position(0, 0);
			lastLexPosition = new Position(0, 0);			
		}
		Range lexRange = new Range(firstLexPosition, lastLexPosition);
		return lexRange;
	}

	/// The first source line number
	public int firstLineNumber() {
		if(firstParserToken == null) return 0;
		return firstParserToken.firstLineNumber();			
	}

	/// The last source line number
	public int lastLineNumber() {
		if(lastParserToken == null) return 0;
		return lastParserToken.lastLineNumber();			
	}
	
	@Override
	public String toString() {
		return ""+owner+":"+ Util.edRange(getLexRange());
	}

}
