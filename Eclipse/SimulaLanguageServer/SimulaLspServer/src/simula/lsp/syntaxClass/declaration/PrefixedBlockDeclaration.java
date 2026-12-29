/// (CC) This work is licensed under a Creative Commons
/// Attribution 4.0 International License.
/// 
/// You find a copy of the License on the following
/// page: https://creativecommons.org/licenses/by/4.0/
package simula.lsp.syntaxClass.declaration;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.attribute.SourceFileAttribute;
import java.lang.classfile.constantpool.ConstantPoolBuilder;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;

import simula.lsp.builder.AttributeInputStream;
import simula.lsp.builder.AttributeOutputStream;
import simula.lsp.builder.JavaSourceFileCoder;
import simula.lsp.builder.Parse;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.builder.token.Identifier;
import simula.lsp.builder.token.LexToken;
import simula.lsp.builder.token.LexTokenRange;
import simula.lsp.coder.SimulaCoder;
import simula.lsp.syntaxClass.HiddenSpecification;
import simula.lsp.syntaxClass.ProtectedSpecification;
import simula.lsp.syntaxClass.expression.Expression;
import simula.lsp.syntaxClass.expression.VariableExpression;
import simula.lsp.syntaxClass.statement.Statement;
import simula.lsp.utilities.ClassHierarchy;
import simula.lsp.utilities.DeclarationList;
import simula.lsp.utilities.LabelList;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.ObjectKind;
import simula.lsp.utilities.ObjectList;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.RTS;
import simula.lsp.utilities.Util;

/// Prefixed Block Declaration.
/// <pre>
/// Simula Standard: 4.10.1 Prefixed blocks
/// 
///  prefixed-block = block-prefix main-block
///  
///     block-prefix = class-identifier [ actual-parameter-part ]
///     
///     main-block
///        = block
///        | compound-statement
///        
///       actual-parameter-part = "(" actual-parameter { , actual-parameter } ")"
///       
///          actual-parameter = expression
///                           | array-identifier-1
///                           | switch-identifier
///                           | procedure-identifier-1
///          
///          compound-statement = BEGIN statement { ; statement } END
/// 
/// </pre>
/// 
/// Link to GitHub: <a href=
/// "https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/declaration/PrefixedBlockDeclaration.java">
/// <b>Source File</b></a>.
/// 
/// @author SIMULA Standards Group
/// @author Øystein Myhre Andersen
public final class PrefixedBlockDeclaration extends ClassDeclaration {
	
	/// The block prefix.
	public VariableExpression blockPrefix;

	// ***********************************************************************************************
	// *** CONSTRUCTOR
	// ***********************************************************************************************
	/// PrefixedBlock.
	/// @param isMainModule true: this is the main module.
	private PrefixedBlockDeclaration(final boolean isMainModule) {
		super(null);
//		if(isMainModule)
//			modifyIdentifier(Global.sourceName);
//		else modifyIdentifier("PBLK" + firstLineNumber());
	}

	// ***********************************************************************************************
	// *** Expect Prefixed Block
	// ***********************************************************************************************
	/// Parse Utility: Expect PrefixedBlockDeclaration
	/// @param blockPrefix the block prefix
	/// @param isMainModule true if main module
	/// @return the resulting PrefixedBlockDeclaration
	public static PrefixedBlockDeclaration expectPrefixedBlock(final SimulaBuilder simBuilder, final VariableExpression blockPrefix,boolean isMainModule) {
		PrefixedBlockDeclaration block=new PrefixedBlockDeclaration(isMainModule);
//		block.tokenRange = new LexTokenRange(simBuilder.getPrevParserToken());
//		block.tokenRange.setFirstParserToken(simBuilder.getPrevParserToken());
		LexToken beginToken = simBuilder.getPrevParserToken();
		Util.println("\nPrefixedBlockDeclaration.expectPrefixedBlock: BEGIN beginToken=" + beginToken);
//		block.tokenRange = new LexTokenRange(beginToken);
		block.tokenRange.setFirstParserToken(beginToken);
		
		block.declarationKind=ObjectKind.PrefixedBlock;
		Util.ASSERT(blockPrefix != null,"blockPrefix == null");
		block.blockPrefix = blockPrefix;
		block.prefix = blockPrefix.identifier;
		block.isMainModule=isMainModule;
		String ID = (isMainModule)? simBuilder.lspDocument.sourceName : block.prefix.value + "_Begin";
		block.modifyIdentifier(new Identifier(ID));
		if (Option.internal.TRACE_PARSE) Parse.TRACE("Parse PrefixedBlock");
		
		block.parseBlock(simBuilder);
		
//		LexToken endToken = simBuilder.getCurrentParserToken();
		LexToken endToken = simBuilder.getPrevParserToken();
		Util.println("PrefixedBlockDeclaration.expectPrefixedBlock: ENDOF endToken=" + endToken);
//		block.tokenRange = new LexTokenRange(beginToken, endToken);
//		block.tokenRange.setRange(beginToken, endToken);
		block.tokenRange.setLastParserToken(endToken);

		if (Option.internal.TRACE_PARSE)
			Util.TRACE("Line "+block.firstLineNumber()+": PrefixedBlockDeclaration: "+block);
		LspGlobal.setScope(block.declaredIn);
		return block;
	}

	// ***********************************************************************************************
	// *** Checking
	// ***********************************************************************************************
	@Override
	public void doChecking() {
		if (IS_SEMANTICS_CHECKED())	return;
		LspGlobal.setSourceLineNumber(firstLineNumber());
		LspGlobal.enterScope(this.declaredIn);
			blockPrefix.doChecking();
			prefix = blockPrefix.identifier;
//			getPrefixClass().doChecking();
			prefixClass = getPrefixClass();
			if(prefixClass == null) {
//				Util.diagnosticError(this, "Prefix " + prefix.value + " is not a Class");
				Util.diagnosticError(blockPrefix, "Prefix " + blockPrefix + " is not a Class");
			} else {
				prefixClass.doChecking();
			}
			LabelList.accumLabelList(this);
		LspGlobal.exitScope();
		
		LspGlobal.enterScope(this);
			Util.ASSERT(parameterList.isEmpty(), "Invariant");
			Util.ASSERT(virtualSpecList.isEmpty(), "Invariant");
			Util.ASSERT(hiddenList.isEmpty(), "Invariant");
			Util.ASSERT(protectedList.isEmpty(), "Invariant");
	
			for (Declaration dcl : declarationList)	dcl.doChecking();
			for (Statement stm : statements) stm.doChecking();
		LspGlobal.exitScope();
		SET_SEMANTICS_CHECKED();
	}

	// ***********************************************************************************************
	// *** Coding: doJavaCoding
	// ***********************************************************************************************
	@Override
	public void doJavaCoding(final SimulaCoder simCoder) {
		LspGlobal.setSourceLineNumber(firstLineNumber());
		ASSERT_SEMANTICS_CHECKED();
		if (this.isPreCompiledFromFile != null) {
			if(Option.verbose) Util.println("Skip  doJavaCoding: " + this.identifierValue() + " -- It is read from " + isPreCompiledFromFile);	
			return;
		}
		JavaSourceFileCoder javaCoder = new JavaSourceFileCoder(simCoder, this);
		LspGlobal.enterScope(this);
			labelList.setLabelIdexes();
			boolean duringSTM_Coding=simCoder.duringSTM_Coding;
			simCoder.duringSTM_Coding=false;
			JavaSourceFileCoder.code(simCoder,"@SuppressWarnings(\"unchecked\")");
			String line = "public final class " + getJavaIdentifier();
			if (prefix != null) {
				ClassDeclaration prefixClass = getPrefixClass();
				if(prefixClass != null) line = line + " extends " +prefixClass.getJavaIdentifier();
			}
			else line = line + " extends RTS_BASICIO";
			JavaSourceFileCoder.code(simCoder,line + " {");
			JavaSourceFileCoder.debug(simCoder,"// PrefixedBlockDeclaration: Kind=" + declarationKind + ", BlockLevel=" + getRTBlockLevel()
					+ ", firstLine=" + firstLineNumber() + ", lastLine=" + lastLineNumber() + ", hasLocalClasses="
					+ ((hasLocalClasses) ? "true" : "false") + ", System=" + ((isQPSystemBlock()) ? "true" : "false")
					+ ", detachUsed=" + ((detachUsed) ? "true" : "false"));
			if (isQPSystemBlock())
				JavaSourceFileCoder.code(simCoder,"public boolean isQPSystemBlock() { return(true); }");
			if (isDetachUsed())
				JavaSourceFileCoder.code(simCoder,"public boolean isDetachUsed() { return(true); }");
			JavaSourceFileCoder.debug(simCoder,"// Declare parameters as attributes");
			for (Parameter par : parameterList) {
				String tp = par.toJavaType();
				JavaSourceFileCoder.code(simCoder,"public " + tp + ' ' + par.externalIdent + ';');
			}
			if(this.hasAccumLabel()) {
				JavaSourceFileCoder.debug(simCoder,"// Declare local labels");
				for (LabelDeclaration lab : labelList.getAccumLabels())
					lab.declareLocalLabel(simCoder, this);
			}
			JavaSourceFileCoder.debug(simCoder,"// Declare locals as attributes");
			for (Declaration decl : declarationList) decl.doJavaCoding(simCoder);
			for (VirtualMatch match : virtualMatchList)	match.doJavaCoding(simCoder);
			doCodeConstructor(simCoder);
			simCoder.duringSTM_Coding=true;
			codeClassStatements(simCoder);
			simCoder.duringSTM_Coding=duringSTM_Coding;
	
			if (this.isMainModule) codeMethodMain(simCoder);
			
			javaCoder.codeProgramInfo(simCoder);
			JavaSourceFileCoder.code(simCoder,"}", "End of Class");
		LspGlobal.exitScope();
		javaCoder.closeJavaOutput();
	}

	// ***********************************************************************************************
	// *** Coding Utility: doCodeConstructor
	// ***********************************************************************************************
	/// Coding Utility: Code the constructor.
	private void doCodeConstructor(final SimulaCoder simCoder) {
		JavaSourceFileCoder.debug(simCoder,"// Normal Constructor");
		JavaSourceFileCoder.code(simCoder,"public " + getJavaIdentifier() + edFormalParameterList());
		if (prefix != null) {
			ClassDeclaration prefixClass = this.getPrefixClass();
			if(prefixClass != null) JavaSourceFileCoder.code(simCoder,"super" + prefixClass.edCompleteParameterList());
		} else JavaSourceFileCoder.code(simCoder,"super(staticLink);");
		JavaSourceFileCoder.debug(simCoder,"// Parameter assignment to locals");
		for (Parameter par : parameterList)
			JavaSourceFileCoder.code(simCoder,"this." + par.externalIdent + " = s" + par.externalIdent + ';');
		JavaSourceFileCoder.debug(simCoder,"// Declaration Code");
		for (Declaration decl : declarationList) decl.doDeclarationCoding(simCoder);
		JavaSourceFileCoder.code(simCoder,"}");
	}

	
	@Override
	public void buildByteCode(SimulaCoder simCoder, CodeBuilder codeBuilder) {
		LspGlobal.setSourceLineNumber(firstLineNumber());;
		ASSERT_SEMANTICS_CHECKED();
		if (this.isPreCompiledFromFile != null) {
			if(Option.verbose)
				Util.println("Skip  buildClassFile: " + this.identifierValue()+" extends " + this.prefix + " -- It is read from " + isPreCompiledFromFile);		
		} else {
			try { createJavaClassFile(simCoder); } catch (IOException e) { e.printStackTrace(); }
		}

		// ===================================================
		//  new adHoc05_PBLK14((_CUR), par1, ...)._STM();
		// ===================================================
		ConstantPoolBuilder pool=codeBuilder.constantPool();
		ClassDesc CD_pblk=this.getClassDesc();
		codeBuilder
			.new_(CD_pblk)
			.dup()
			.getstatic(RTS.FRE.RTObject_CUR(pool));

		// Push parameters
		if(blockPrefix.checkedParams != null)
			for(Expression expr:blockPrefix.checkedParams)
				expr.buildEvaluation(simCoder, null, codeBuilder);

		codeBuilder.invokespecial(CD_pblk, "<init>", this.getConstructorMethodTypeDesc());

		// _STM();
		//         new adHoc00_PBLK4((_CUR))._START();
		if(isDetachUsed()) {
			RTS.invokevirtual_CLASS_START(codeBuilder);
		} else {
			codeBuilder.invokevirtual(CD_pblk,"_STM", MethodTypeDesc.ofDescriptor("()Lsimula/runtime/RTS_RTObject;"));
		}
		codeBuilder.pop();			
	}

	// ***********************************************************************************************
	// *** ByteCoding: buildClassFile
	// ***********************************************************************************************
	@Override
	public byte[] buildClassFile(final SimulaCoder simCoder) {
		labelList.setLabelIdexes();
		ClassDesc CD_ThisClass = currentClassDesc();
		ClassDesc CD_SuperClass = superClassDesc();
		if(Option.verbose) Util.println("Begin buildClassFile: PrefixecBlock " + CD_ThisClass + " extends " + CD_SuperClass);
		
		ClassHierarchy.addClassToSuperClass(CD_ThisClass, this.superClassDesc());
		
		byte[] bytes = ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(ClassHierarchy.getResolver())).build(CD_ThisClass,
				classBuilder -> {
					classBuilder
						.with(SourceFileAttribute.of(simCoder.lspDocument.sourceFileName))
						.withFlags(ClassFile.ACC_PUBLIC + ClassFile.ACC_SUPER)
						.withSuperclass(this.superClassDesc());

					if(this.hasAccumLabel())
						for (LabelDeclaration lab : labelList.getAccumLabels())
							lab.buildDeclaration(simCoder, classBuilder,this);
					
					for (Declaration decl : declarationList)
						decl.buildDeclaration(simCoder, classBuilder,this);
					
					for(Parameter par:parameterList)
						par.buildDeclaration(simCoder, classBuilder,this);
					
					for (VirtualSpecification virtual : virtualSpecList)
						if (!virtual.hasDefaultMatch)
							virtual.buildMethod(classBuilder);
					
					for (VirtualMatch match : virtualMatchList)
						match.buildMethod(classBuilder);

					classBuilder
						.withMethodBody("<init>", MethodTypeDesc.ofDescriptor(edConstructorSignature()), ClassFile.ACC_PUBLIC,
							codeBuilder -> buildConstructor(simCoder, codeBuilder))
						.withMethodBody("_STM", MethodTypeDesc.ofDescriptor("()Lsimula/runtime/RTS_RTObject;"), ClassFile.ACC_PUBLIC,
							codeBuilder -> buildMethod_STM(simCoder, codeBuilder) );
					
					if (isQPSystemBlock())
						classBuilder
							.withMethodBody("isQPSystemBlock", MethodTypeDesc.ofDescriptor("()Z"), ClassFile.ACC_PUBLIC,
								codeBuilder -> buildIsQPSystemBlock(codeBuilder));
					
					if (isDetachUsed())
						classBuilder
							.withMethodBody("isDetachUsed", MethodTypeDesc.ofDescriptor("()Z"), ClassFile.ACC_PUBLIC,
								codeBuilder -> buildIsMethodDetachUsed(codeBuilder));
					
					if (this.isMainModule)
						classBuilder
							.withMethodBody("main", MethodTypeDesc.ofDescriptor("([Ljava/lang/String;)V"),
									ClassFile.ACC_PUBLIC + ClassFile.ACC_STATIC + ClassFile.ACC_VARARGS,
								codeBuilder -> buildMethodMain(simCoder, codeBuilder));
				}
		);
		return(bytes);
	}


	// ***********************************************************************************************
	// *** Printing Utility: print
	// ***********************************************************************************************
	@Override
	public void print(final int indent) {
    	String spc=edIndent(indent);
		StringBuilder s = new StringBuilder(spc);
		s.append('[').append(sourceBlockLevel).append(':').append(getRTBlockLevel()).append("] ");
		if (prefix != null)	s.append(prefix).append(' ');
		s.append(ObjectKind.edit(declarationKind)).append(' ').append(identifierValue());
		s.append('[').append(externalIdent).append("] ");
		s.append(Parameter.editParameterList(parameterList));
		Util.println(s.toString());
		String beg = "begin[" + edScopeChain() + ']';
		Util.println(spc + beg);
		for (Declaration decl : declarationList) decl.print(indent + 1);
		for (Statement stm : statements) stm.print(indent + 1);
		Util.println(spc + "end[" + edScopeChain() + ']');
	}
	
	@Override
	public void printTree(final int indent) {
		// verifyTree(head);
		String tail = (IS_SEMANTICS_CHECKED()) ? "  BL=" + getRTBlockLevel() : "";
		if(isPreCompiledFromFile != null) tail = tail + " From: " + isPreCompiledFromFile;
		Util.println(edTreeIndent(indent) + blockPrefix + " begin" + tail + " nParam=" + parameterList.size());
		if(labelList != null) labelList.printTree(indent + 1);
		for(Parameter p : parameterList) p.printTree(indent + 1);
		printDeclarationList(indent + 1);
		printStatementList(indent + 1);
	}

	@Override
	public String toString() {
		return ("PrefixedBlockDeclaration: " + identifierValue() + '[' + externalIdent + "] Kind=" + declarationKind + ", BlockPrefix=" + blockPrefix);
	}

	// ***********************************************************************************************
	// *** Attribute File I/O
	// ***********************************************************************************************
	/// Private Constructor used by Attribute File I/O.
	private PrefixedBlockDeclaration() {
		super(null);
		this.tokenRange.owner = null;
	}

	public void writeObject(AttributeOutputStream oupt) throws IOException {
		Util.TRACE_OUTPUT("PrefixedBlockDeclaration: " + identifierValue() + ", Declared in: " + declaredIn);
		oupt.writeKind(declarationKind); // Mark: This is a PrefixedBlockDeclaration
		oupt.writeIdentifier(identifier);
		oupt.writeShort(OBJECT_SEQU);
		// *** SyntaxElement
		
		
		// *** Declaration
		//oupt.writeIdentifier(identifier);
		oupt.writeString(externalIdent);
		oupt.writeType(type);// Declaration
		
		// *** DeclarationScope
		oupt.writeString(sourceFileName);
		oupt.writeBoolean(hasLocalClasses);
		LabelList.writeLabelList(labelList, oupt);
		DeclarationList decls = prep(declarationList);
		decls.writeObject(oupt);

		// *** BlockDeclaration
		oupt.writeBoolean(isMainModule);
		oupt.writeObjectList(statements);
		
		// *** ClassDeclaration
		oupt.writeIdentifier(prefix);
		oupt.writeBoolean(detachUsed);
		oupt.writeObjectList(parameterList);
		oupt.writeObjectList(virtualSpecList);
		oupt.writeObjectList(hiddenList);
		oupt.writeObjectList(protectedList);
		oupt.writeObjectList(statements1);
		
		// *** PrefixedBlockDeclaration
		oupt.writeObj(blockPrefix);
	}

	/// Read and return an object.
	/// @param inpt the AttributeInputStream to read from
	/// @return the object read from the stream.
	/// @throws IOException if something went wrong.
	@SuppressWarnings("unchecked")
	public static PrefixedBlockDeclaration readObject(final AttributeInputStream inpt) throws IOException {
		PrefixedBlockDeclaration pbl = new PrefixedBlockDeclaration();
		pbl.identifier = inpt.readIdentifier();
		pbl.declarationKind = ObjectKind.Class;
		pbl.OBJECT_SEQU = inpt.readSEQU(pbl);
		// *** SyntaxElement

		// *** Declaration
		//pbl.identifier = inpt.readIdentifier();
		pbl.externalIdent = inpt.readString();
		pbl.type = inpt.readType();

		// *** DeclarationScope
		pbl.sourceFileName = inpt.readString();
		pbl.hasLocalClasses = inpt.readBoolean();
		pbl.labelList = LabelList.readLabelList(inpt);
		pbl.declarationList = DeclarationList.readObject(inpt);

		// *** BlockDeclaration
		pbl.isMainModule = inpt.readBoolean();
		pbl.statements = (ObjectList<Statement>) inpt.readObjectList();
		
		// *** ClassDeclaration
		pbl.prefix = inpt.readIdentifier();
		pbl.detachUsed = inpt.readBoolean();
		pbl.parameterList = (ObjectList<Parameter>) inpt.readObjectList();
		pbl.virtualSpecList = (ObjectList<VirtualSpecification>) inpt.readObjectList();
		pbl.hiddenList = (ObjectList<HiddenSpecification>) inpt.readObjectList();
		pbl.protectedList = (ObjectList<ProtectedSpecification>) inpt.readObjectList();
		pbl.statements1 = (ObjectList<Statement>) inpt.readObjectList();
		
		// *** PrefixedBlockDeclaration
		pbl.blockPrefix = (VariableExpression) inpt.readObj();
		
		pbl.isPreCompiledFromFile = inpt.jarFileName;
		Util.TRACE_INPUT("END Read PrefixedBlockDeclaration: " + pbl.identifierValue() + ", Declared in: " + pbl.declaredIn);
		LspGlobal.setScope(pbl.declaredIn);
		return(pbl);
	}

}
