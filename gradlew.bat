@rem
@rem Copyright 2015 the original author or authors.
@rem
@rem Licensed under the Apache License, Version 2.0 (the "License");
@rem you may not use this file except in compliance with the License.
@rem You may obtain a copy of the License at
@rem
@rem      https://www.apache.org/licenses/LICENSE-2.0
@rem
@rem Unless required by applicable law or agreed to in writing, software
@rem distributed under the License is distributed on an "AS IS" BASIS,
@rem WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
@rem See the License for the specific language governing permissions and
@rem limitations under the License.
@rem

@if "%DEBUG%"=="" @echo off
@rem ##########################################################################
@rem
@rem  Gradle startup script for Windows
@rem
@rem ##########################################################################

@rem Set local scope for the variables with windows NT shell
if "%OS%"=="Windows_NT" setlocal

set DIRNAME=%~dp0
if "%DIRNAME%"=="" set DIRNAME=.
@rem This is normally unused
set APP_BASE_NAME=%~n0
set APP_HOME=%DIRNAME%..

set GRADLE_HOME=%APP_HOME%\gradle\wrapper\dists\gradle-8.5-bin\gradle-8.5
set JAVA_HOME=%USERPROFILE%\jdk\jdk-17.0.21.1+2
set DEFAULT_JVM_OPTS="-Xmx64m" "-Xms64m"
set CLASSPATH=%GRADLE_HOME%\lib\gradle-launcher-8.5.jar;%GRADLE_HOME%\lib\groovy-3.0.17.jar;%GRADLE_HOME%\lib\groovy-ant-3.0.17.jar;%GRADLE_HOME%\lib\groovy-astbuilder-3.0.17.jar;%GRADLE_HOME%\lib\groovy-json-3.0.17.jar;%GRADLE_HOME%\lib\groovy-nio-3.0.17.jar;%GRADLE_HOME%\lib\groovy-swing-3.0.17.jar;%GRADLE_HOME%\lib\groovy-templates-3.0.17.jar;%GRADLE_HOME%\lib\groovy-xml-3.0.17.jar;%GRADLE_HOME%\lib\commons-compress-1.21.jar;%GRADLE_HOME%\lib\commons-io-2.11.0.jar;%GRADLE_HOME%\lib\commons-lang-2.6.jar;%GRADLE_HOME%\lib\ant-1.10.13.jar;%GRADLE_HOME%\lib\antlr4-runtime-4.7.2.jar;%GRADLE_HOME%\lib\asm-9.5.jar;%GRADLE_HOME%\lib\asm-commons-9.5.jar;%GRADLE_HOME%\lib\asm-tree-9.5.jar;%GRADLE_HOME%\lib\gson-2.8.9.jar;%GRADLE_HOME%\lib\javaparser-core-3.17.0.jar;%GRADLE_HOME%\lib\jansi-1.18.jar

@rem Execute Gradle
"%JAVA_HOME%\bin\java.exe" %DEFAULT_JVM_OPTS% %JAVA_OPTS% %GRADLE_OPTS% "-Dorg.gradle.appname=%APP_BASE_NAME%" -classpath "%CLASSPATH%" org.gradle.launcher.GradleMain %*

:end
@rem End local scope for the variables with windows NT shell
if "%ERRORLEVEL%" equ 0 goto mainEnd

:fail
set EXIT_CODE=%ERRORLEVEL%
if %EXIT_CODE% equ 0 set EXIT_CODE=1
if not ""=="%GRADLE_EXIT_CONSOLE%" exit /b %EXIT_CODE%
exit /b %EXIT_CODE%

:mainEnd
if "%OS%"=="Windows_NT" endlocal
:omega