/// (CC) This work is licensed under a Creative Commons
/// Attribution 4.0 International License.
/// 
/// You find a copy of the License on the following
/// page: https://creativecommons.org/licenses/by/4.0/
package simula.lsp.syntaxClass.declaration;

import java.lang.classfile.ClassBuilder;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.constantpool.ConstantPoolBuilder;
import java.lang.classfile.constantpool.FieldRefEntry;
import java.util.List;
import java.util.Vector;

import org.eclipse.lsp4j.FoldingRange;

import simula.lsp.builder.Parse;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.builder.token.IdentifierToken;
import simula.lsp.builder.token.LexToken;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.ProtectedSpecification;
import simula.lsp.syntaxClass.SyntaxElement;
import simula.lsp.syntaxClass.Type;
import simula.lsp.utilities.KeyWord;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

/// Declaration.
///  
/// <pre>
///  
/// Simula Standard: Chapter 5. Declarations
///  
///    declaration
///       = simple-variable-declaration
///       | array-declaration
///       | switch-declaration
///       | procedure-declaration
///       | class-declaration
///       | external-declaration
///  </pre>
/// This class is prefix to DeclarationScope, ExternalDeclaration, Parameter,
/// SimpleVariableDeclaration, VirtualSpecification, VirtualMatch, ArrayDeclaration
///  
/// Link to GitHub: <a href=
/// "https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/declaration/Declaration.java">
/// <b>Source File</b></a>.
/// 
/// @author Øystein Myhre Andersen
public abstract class Declaration extends SyntaxElement {

	/// The type
	public Type type = null;

	/// Indicates that this declaration is protected.
	public ProtectedSpecification isProtected; // Set during Checking

	/// Simula IdentifierToken from Source Text
	public IdentifierToken identifier;
	
	public String identifierValue() {
		return (identifier == null)? "null" : identifier.value;
	}

	/// External IdentifierToken set by doChecking
	public String externalIdent;

	/// The DeclarationScope in which this Declaration is defined.
	public DeclarationScope declaredIn;

	/// The declarationKind.
	public int declarationKind;


	// ***********************************************************************************************
	// *** Constructor
	// ***********************************************************************************************
	/// Create a new Declaration.
	/// @param identifier the given identifier
	protected Declaration(final IdentifierToken identifier) {
		this.identifier = identifier;
		if(identifier != null) this.externalIdent = identifierValue(); // May be overwritten
		declaredIn = LspGlobal.getCurrentScope();
		checkAlreadyDefined();
	}

	/// Returns the Java identifier for this declaration.
	/// @return the Java identifier for this declaration
	public final String getJavaIdentifier() {
		return (this.externalIdent);
	} // May be redefined

	/// Check if a declaration with this identifier is already defined.
	protected void checkAlreadyDefined() {
		int lno = 0;
		boolean error = false;
		boolean warning = false;
		if (identifier == null)						 return;
		if (identifier.equals("_RESULT"))			 return;
		if (declaredIn == null)						 return;
		if (declaredIn instanceof StandardClass)	 return;
		if (declaredIn instanceof StandardProcedure) return;
		Vector<Parameter> parameterList;
		if (declaredIn instanceof ProcedureDeclaration proc)
			 parameterList = proc.parameterList;
		else if (declaredIn instanceof ClassDeclaration cls)
			 parameterList = cls.parameterList;
		else parameterList = null; // No parameters

		if (parameterList != null) {
			for (Declaration decl : parameterList)
				if (Util.equals(decl.identifier, identifier)) {
					lno = decl.sourceLineNumber();
					warning = true;
					break;
				}
		}
		LOOP: for (Declaration decl : declaredIn.declarationList) {
			if (decl == null)
				return; // Error recovery
			if (decl.identifier == null)
				return; // Error recovery
			if (Util.equals(decl.identifier, identifier)) {
				lno = decl.sourceLineNumber();
				error = true;
				break LOOP;
			}
		}
//		Util.println("Declaration.checkAlreadyDefined: " + this.getClass().getSimpleName());
		String msg = identifierValue() + " is alrerady defined at line " + lno + " in " + declaredIn.identifierValue();
		if (error) Util.diagnosticError(this, msg);
		else if (warning) Util.warning(this, msg);
	}

	/// Parse a declaration and add it to the given declaration list.
	/// @param enclosure the owning block.
	/// @return true if a declaration was found, false otherwise
//	protected static boolean acceptDeclaration(final PsiBuilder simBuilder, final BlockDeclaration enclosure) {
	protected static Vector<SyntaxElement> acceptDeclaration(final SimulaBuilder simBuilder) {
		if (Option.internal.TRACE_PARSE)
			Parse.TRACE("Parse Declaration");
		LexToken firstParserToken = simBuilder.getCurrentParserToken();
		Declaration decl = null;
//		Util.println("Declaration.acceptDeclaration: BEFORE acceptIdentifier");
		IdentifierToken maybePrefix = Parse.acceptIdentifier(simBuilder);
//		Util.println("Declaration.acceptDeclaration: AFTER acceptIdentifier");
		if (maybePrefix != null) {
//			Util.println("Declaration.acceptDeclaration: maybePrefix="+maybePrefix);
			if (Parse.accept(simBuilder, KeyWord.CLASS)) {
//				Util.println("Declaration.acceptDeclaration: CLASS");
				decl = ClassDeclaration.expectClassDeclaration(simBuilder, maybePrefix);
			} else {
//				Util.println("Declaration.acceptDeclaration: NOT CLASS");
				
				Parse.saveCurrentToken(simBuilder); // IdentifierToken is NOT a class prefix.
				return null;
			}
		} else if (Parse.accept(simBuilder, KeyWord.ARRAY))
			return ArrayDeclaration.expectArrayDeclaration(simBuilder, Type.Real); // Default type real for arrays
		else if (Parse.accept(simBuilder, KeyWord.PROCEDURE))
			decl = ProcedureDeclaration.expectProcedureDeclaration(simBuilder, null);
		else if (Parse.accept(simBuilder, KeyWord.PRIOR)) {
			Util.warning(simBuilder, "Keyword 'prior' ignored - prior procedure is not implemented");
			Type type = Parse.acceptType(simBuilder);
			Parse.expect(simBuilder, KeyWord.PROCEDURE);
			decl = ProcedureDeclaration.expectProcedureDeclaration(simBuilder, type);
		} else if (Parse.accept(simBuilder, KeyWord.CLASS))
			decl = ClassDeclaration.expectClassDeclaration(simBuilder, null);
		else if (Parse.accept(simBuilder, KeyWord.SWITCH)) {
			IdentifierToken ident = Parse.acceptIdentifier(simBuilder);
			if (ident == null) {
				// Switch Statement
				Parse.saveCurrentToken(simBuilder);
				return null;
			}
			decl = new SwitchDeclaration(simBuilder, ident);
		} else if (Parse.accept(simBuilder, KeyWord.EXTERNAL)) {
			Vector<SyntaxElement> ext = ExternalDeclaration.expectExternalDeclaration(simBuilder);	
			return ext;
		} else {
			Type type = Parse.acceptType(simBuilder);
			if (type == null) return null;
			
			if (Parse.accept(simBuilder, KeyWord.PROCEDURE)) {
				decl = ProcedureDeclaration.expectProcedureDeclaration(simBuilder, type);
			}
			else if (Parse.accept(simBuilder, KeyWord.ARRAY)) {
				return ArrayDeclaration.expectArrayDeclaration(simBuilder, type);
			}
			else 
				return SimpleVariableDeclaration.expectSimpleVariable(simBuilder, type);
			
			if (Option.internal.TRACE_PARSE)
				Parse.TRACE("Parse Declaration(2)");
		}
		if(decl != null) {
			LexToken lastParserToken = simBuilder.getCurrentParserToken();
			decl.setFirstParserToken(firstParserToken);
			decl.setLastParserToken(lastParserToken);
//			Util.println("Declaration.acceptDeclaration: " + decl.getClass().getSimpleName() + " range = " + Util.edRange(decl.getLexRange()));
		}
		Vector<SyntaxElement> declarations = new Vector<SyntaxElement>();
		declarations.add(decl);
		return declarations;
	}

	public BlockDeclaration getEnclosingBlock() {
		DeclarationScope enc = this.declaredIn;
		while(! (enc instanceof BlockDeclaration)) enc = enc.declaredIn;
		return (BlockDeclaration) enc;
	}

	// ***********************************************************************************************
	// *** Utility: isCompatibleClasses -- Used by IS/IN/QUA-checking and Inspect WHEN
	// ***********************************************************************************************
	/// Check if these classes are compatible.
	/// @param other the other ClassDeclaration
	/// @return the resulting boolean value
	public boolean isCompatibleClasses(final Declaration other) {
		if (!(this instanceof ClassDeclaration))
			Util.diagnosticError(this, "" + this.identifierValue() + " is not a class");
		if (!(other instanceof ClassDeclaration))
			Util.diagnosticError(other, "" + other.identifierValue() + " is not a class");

		if (((ClassDeclaration) this).isSubClassOf((ClassDeclaration) other))
			return (true);
		return (((ClassDeclaration) other).isSubClassOf((ClassDeclaration) this));
	}

	/// Output Java ByteCode. Treat Declaration.
	/// @param classBuilder the classBuilder to use.
	/// @param encloser the owning block.
	public void buildDeclaration(final SimulaCoder simCoder, final ClassBuilder classBuilder, final BlockDeclaration encloser) {
		Util.IERR("Method buildDeclaration need a redefinition in "+this.getClass().getSimpleName());
	}

	/// ClassFile coding utility: get getFieldIdentifier.
	/// @return the resulting String.
	public String getFieldIdentifier() {
		Util.IERR("Method getFieldIdentifier need a redefinition in "+this.getClass().getSimpleName());
		return(null);
	}
	
	/// ClassFile coding utility: get FieldRefEntry of this variable or parameter.
	/// This method is redefined in: SimpleVariableDeclaration, Parameter,
	/// LabelDeclaration, InspectVariableDeclaration and UndefinedDeclaration.
	/// @param pool the ConstantPoolBuilder to use.
	/// @return the FieldRefEntry of this Declaration if any.
	public FieldRefEntry getFieldRefEntry(final ConstantPoolBuilder pool) {
		Util.IERR();
		return null;
	}

	/// Output Java ByteCode. Build init code for an Attribute.
	/// @param codeBuilder the codeBuilder to use.
	public void buildInitAttribute(CodeBuilder codeBuilder) {
		LspGlobal.setSourceLineNumber(firstLineNumber());
		Util.IERR("Method buildInitAttribute need a redefinition in "+this.getClass().getSimpleName());
	}

	/// Output Java ByteCode. Build declaration code for an Attribute.
	/// @param codeBuilder the codeBuilder to use.
	public void buildDeclarationCode(final SimulaCoder simCoder, final CodeBuilder codeBuilder) {
		LspGlobal.setSourceLineNumber(firstLineNumber());
		// Default: No code
	}

}
