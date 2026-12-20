package refresh.workers.cwlib.jobs;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Iterator;
import java.util.regex.Pattern;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cwlib.types.archives.Fart;
import cwlib.types.archives.Fat;
import cwlib.types.archives.FileArchive;
import cwlib.types.archives.SaveArchive;
import cwlib.util.Bytes;
import cwlib.util.Crypto;
import cwlib.util.FileIO;
import refresh.workers.WorkContext;
import refresh.workers.WorkerJob;

public class ImportFarcDataJob extends WorkerJob {
    private static final Logger logger = LogManager.getLogger();
    public boolean complete = false;

    @Override
    public void executeJob(WorkContext context) throws IOException {
        if (this.complete) return;

        Path subDirectoryPath = Path.of(context.Config.DataStorePath, "importFarcData");
        if (!Files.isDirectory(subDirectoryPath)) {
            logger.debug("sub-directory 'importFarcData' doesn't exist!");
            return;
        }

        File subDirectory = new File(subDirectoryPath.toString());
        File[] files = subDirectory.listFiles();
        logger.info("Found {} files in sub-directory 'importFarcData'.", files.length);

        for (File file : files) {
            Fart fart;

            if (file.isDirectory()) {
                Path paramSfoPath = Path.of(file.getAbsolutePath(), "PARAM.SFO");
                Path zeroSavePath = Path.of(file.getAbsolutePath(), "0");
                if (!Files.exists(paramSfoPath) || !Files.exists(zeroSavePath)) {
                    logger.info("Directory '" + file.getName() + "' doesn't contain '" + paramSfoPath.toString() + "' nor '" + zeroSavePath.toString() + "', so it's not a backup. Skipping.");
                    continue;
                }

                // totally not copied from CWLib toolkit.windows.Toolkit
                Pattern regex = Pattern.compile("BIG\\d+");
                File[] fragments = file.listFiles((dir, name) -> regex.matcher(name).matches());
                logger.info("Found " + fragments.length + " applicable files in backup directory '" + file.getName() + "'.");
                
                byte[][] data = new byte[fragments.length + 2][];

                // TODO 0 isn't properly being decrypted from this?
                byte[] zeroSaveFragment = FileIO.read(zeroSavePath.toString());
                data[0] = Crypto.XXTEA(zeroSaveFragment, true);
                data[fragments.length + 1] = new byte[] { 0x46, 0x41, 0x52, 0x34 };

                for (int i = 0; i < fragments.length; ++i)
                {
                    File fragmentFile = fragments[i];
                    logger.info("Decrypting backup file '" + fragmentFile.getName() + "'.");

                    byte[] fragment = FileIO.read(fragmentFile.getAbsolutePath());
                    if (i + 1 == fragments.length)
                        fragment = Arrays.copyOfRange(fragment, 0, fragment.length - 4);
                    data[i + 1] = Crypto.XXTEA(fragment, true);
                }

                byte[] content = Bytes.combine(data);
                FileIO.write(content, Path.of(subDirectory.toString(), file.getName() + "_Decrypted").toString()); // for debugging
                fart = new SaveArchive(content);
            }

            else if (file.getName().endsWith(".farc")) {
                logger.info("Loading file {} as FileArchive.", file.getName());
                fart = new FileArchive(file);
            }
            else if (file.getName().startsWith("littlefart") || file.getName().startsWith("bigfart")) {
                logger.info("Loading file {} as SaveArchive.", file.getName());
                fart = new SaveArchive(file);
            }
            else {
                logger.debug("File {} seems to not be a farc, skipping.", file.getName());
                continue;
            }

            Iterator<Fat> fats = fart.iterator();

            while (fats.hasNext()) {
                Fat fat = fats.next();
                String hash = fat.getSHA1().toString();
                byte[] content = fart.extract(fat);

                Path targetPath = Path.of(context.Config.DataStorePath, hash);
                Files.write(targetPath, content);
                logger.info("Wrote '" + hash + "' from farc '" + file.getName() + "' into datastore root");
            }
        }

        this.complete = true;
    }
}
